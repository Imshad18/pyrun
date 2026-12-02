"""PyRun runtime core.

Runs user code, routes stdout/stderr/input to the app, and drives pip in-process
(Android has no separate python executable, so every "subprocess" pip would start
is executed inside this interpreter instead).
"""

import builtins
import contextlib
import ctypes
import io
import json
import os
import queue
import runpy
import shutil
import sys
import threading
import time
import traceback
import zipfile

SITE = None        # user-installed packages (pip --target)
BOOT = None        # bundled pip / setuptools / build backends
FILES = None
CACHE = None
IMAGES = None
CHAQUO_INDEX = "https://chaquo.com/pypi-13.1"

_real_sleep = time.sleep
_tls = threading.local()
_run_lock = threading.Lock()
_run = {"ident": None, "stop": False, "sink": None}
_input_q = queue.Queue()
_STOP = object()


# ---------------------------------------------------------------- output routing

class _SinkWriter:
    """Buffers text and pushes it to an app-side sink (a Java object or mock)."""

    def __init__(self, sink, is_err):
        self.sink = sink
        self.is_err = is_err
        self.buf = []
        self.size = 0
        self.last = time.monotonic()
        self.lock = threading.Lock()

    def write(self, s):
        if not s:
            return
        with self.lock:
            self.buf.append(s)
            self.size += len(s)
            now = time.monotonic()
            if self.size > 8192 or now - self.last > 0.04:
                self._flush_locked(now)

    def _flush_locked(self, now=None):
        if self.buf:
            text = "".join(self.buf)
            self.buf = []
            self.size = 0
            try:
                self.sink.onOutput(text, self.is_err)
            except Exception:
                pass
        self.last = now or time.monotonic()

    def flush(self):
        with self.lock:
            self._flush_locked()


class _Router(io.TextIOBase):
    """sys.stdout / sys.stderr replacement. Each thread can have its own target
    (pip runs in parallel with user code); other threads use the current run."""

    def __init__(self, is_err, fallback):
        self.is_err = is_err
        self.fallback = fallback

    def _target(self):
        w = getattr(_tls, "err" if self.is_err else "out", None)
        if w is None:
            w = _default["err" if self.is_err else "out"]
        return w

    def write(self, s):
        if not isinstance(s, str):
            s = str(s)
        t = self._target()
        if t is None:
            try:
                self.fallback.write(s)
            except Exception:
                pass
        else:
            t.write(s)
        return len(s)

    def flush(self):
        t = self._target()
        if t is not None:
            t.flush()

    def isatty(self):
        return False

    def writable(self):
        return True

    @property
    def encoding(self):
        return "utf-8"

    @property
    def errors(self):
        return "replace"

    def fileno(self):
        raise io.UnsupportedOperation("fileno")


_default = {"out": None, "err": None}
_writers = []


def _flusher():
    while True:
        _real_sleep(0.05)
        for w in list(_writers):
            try:
                w.flush()
            except Exception:
                pass


def _bind_thread(sink):
    out, err = _SinkWriter(sink, False), _SinkWriter(sink, True)
    _tls.out, _tls.err = out, err
    _writers.extend([out, err])
    return out, err


def _unbind_thread(pair):
    for w in pair:
        w.flush()
        with contextlib.suppress(ValueError):
            _writers.remove(w)
    _tls.out = _tls.err = None


# ---------------------------------------------------------------- input()

class _Stdin(io.TextIOBase):
    def readable(self):
        return True

    def readline(self, size=-1):
        return _read_line("") + "\n"

    def read(self, size=-1):
        return self.readline()

    def isatty(self):
        return False

    @property
    def encoding(self):
        return "utf-8"

    def fileno(self):
        raise io.UnsupportedOperation("fileno")


def _read_line(prompt):
    sink = _run["sink"]
    if prompt:
        sys.stdout.write(str(prompt))
    for w in list(_writers):
        w.flush()
    if sink is None:
        raise EOFError("no console attached")
    try:
        sink.onInputRequest(str(prompt))
    except Exception:
        pass
    while True:
        try:
            item = _input_q.get(timeout=0.1)
            break
        except queue.Empty:
            if _run["stop"] and threading.get_ident() == _run["ident"]:
                raise KeyboardInterrupt
    if item is _STOP:
        raise KeyboardInterrupt
    if item is None:
        raise EOFError
    return item


def _input(prompt=""):
    line = _read_line(prompt)
    # echo is done by the app console
    return line


def feed_input(line):
    _input_q.put(line)


def feed_eof():
    _input_q.put(None)


# ---------------------------------------------------------------- stopping

def _sleep(secs):
    end = time.monotonic() + max(0.0, float(secs))
    me = threading.get_ident()
    while True:
        if _run["stop"] and me == _run["ident"]:
            raise KeyboardInterrupt
        left = end - time.monotonic()
        if left <= 0:
            return
        _real_sleep(min(left, 0.05))


def _async_raise(ident, exc):
    func = None
    for lib in (lambda: ctypes.pythonapi,
                lambda: ctypes.PyDLL("libpython%d.%d.so" % sys.version_info[:2])):
        try:
            func = lib().PyThreadState_SetAsyncExc
            break
        except Exception:
            continue
    if func is None:
        return False
    func.argtypes = [ctypes.c_ulong, ctypes.py_object]
    func.restype = ctypes.c_int
    return func(ident, exc) == 1


def request_stop():
    ident = _run["ident"]
    if ident is None:
        return False
    _run["stop"] = True
    _input_q.put(_STOP)
    return _async_raise(ident, KeyboardInterrupt)


def is_running():
    return _run["ident"] is not None


# ---------------------------------------------------------------- matplotlib

class _MplFinder:
    """Wraps matplotlib.pyplot.show so plots appear in the console."""

    def find_spec(self, name, path=None, target=None):
        if name != "matplotlib.pyplot":
            return None
        sys.meta_path.remove(self)
        try:
            import importlib.util
            spec = importlib.util.find_spec(name)
        finally:
            sys.meta_path.insert(0, self)
        if spec is None or spec.loader is None:
            return spec
        orig_exec = spec.loader.exec_module

        def exec_module(module):
            orig_exec(module)
            module.show = _plt_show

        spec.loader.exec_module = exec_module
        return spec


def _plt_show(*args, **kwargs):
    _dump_figures()


def _dump_figures():
    plt = sys.modules.get("matplotlib.pyplot")
    sink = _run["sink"]
    if plt is None or sink is None:
        return
    try:
        nums = plt.get_fignums()
    except Exception:
        return
    for n in nums:
        try:
            fig = plt.figure(n)
            path = os.path.join(IMAGES, "plot_%d_%d.png" % (int(time.time() * 1000), n))
            fig.savefig(path, dpi=120, bbox_inches="tight", facecolor=fig.get_facecolor())
            plt.close(fig)
            for w in list(_writers):
                w.flush()
            sink.onImage(path)
        except Exception as e:
            sys.stderr.write("[plot error] %s\n" % e)


# ---------------------------------------------------------------- native libs

def _preload_native_libs():
    """Wheels from the Chaquopy repository keep shared libraries in
    <site>/chaquopy/lib. Load them globally so extension modules can link."""
    libdir = os.path.join(SITE, "chaquopy", "lib")
    if not os.path.isdir(libdir):
        return
    pending = [os.path.join(libdir, f) for f in os.listdir(libdir) if ".so" in f]
    for _ in range(len(pending) + 1):
        failed = []
        for p in pending:
            try:
                ctypes.CDLL(p, mode=ctypes.RTLD_GLOBAL)
            except OSError:
                failed.append(p)
        if not failed or len(failed) == len(pending):
            break
        pending = failed


# ---------------------------------------------------------------- init

def init(files_dir, cache_dir, wheels_dir, boot_version):
    global SITE, BOOT, FILES, CACHE, IMAGES
    FILES, CACHE = files_dir, cache_dir
    pyroot = os.path.join(files_dir, "python")
    SITE = os.path.join(pyroot, "site-packages")
    BOOT = os.path.join(pyroot, "bootstrap")
    IMAGES = os.path.join(cache_dir, "pyrun_images")
    for d in (SITE, IMAGES):
        os.makedirs(d, exist_ok=True)

    marker = os.path.join(BOOT, ".version")
    current = None
    if os.path.exists(marker):
        with open(marker) as f:
            current = f.read().strip()
    if current != str(boot_version):
        shutil.rmtree(BOOT, ignore_errors=True)
        os.makedirs(BOOT)
        for name in sorted(os.listdir(wheels_dir)):
            if name.endswith(".whl"):
                with zipfile.ZipFile(os.path.join(wheels_dir, name)) as z:
                    z.extractall(BOOT)
        with open(marker, "w") as f:
            f.write(str(boot_version))

    for p in (BOOT, SITE):
        while p in sys.path:
            sys.path.remove(p)
    sys.path.insert(0, BOOT)
    sys.path.insert(0, SITE)

    env = os.environ
    env["HOME"] = files_dir
    env.setdefault("TMPDIR", os.path.join(cache_dir, "tmp"))
    os.makedirs(env["TMPDIR"], exist_ok=True)
    env["PIP_CACHE_DIR"] = os.path.join(cache_dir, "pip")
    env["PIP_CONFIG_FILE"] = os.devnull
    env["PIP_DISABLE_PIP_VERSION_CHECK"] = "1"
    env["PIP_NO_INPUT"] = "1"
    env["PIP_ROOT_USER_ACTION"] = "ignore"
    env["MPLBACKEND"] = "Agg"
    env["MPLCONFIGDIR"] = os.path.join(cache_dir, "mpl")
    env["PYTHONUNBUFFERED"] = "1"
    env["TERM"] = "xterm-256color"
    env["FORCE_COLOR"] = "1"
    env["COLUMNS"] = env.get("COLUMNS", "60")

    if not isinstance(sys.stdout, _Router):
        sys.stdout = _Router(False, sys.__stdout__ or io.StringIO())
        sys.stderr = _Router(True, sys.__stderr__ or io.StringIO())
        threading.Thread(target=_flusher, daemon=True, name="pyrun-flusher").start()
    sys.stdin = _Stdin()
    builtins.input = _input
    time.sleep = _sleep
    if not any(isinstance(f, _MplFinder) for f in sys.meta_path):
        sys.meta_path.insert(0, _MplFinder())
    if not sys.executable:
        sys.executable = "python3"

    _preload_native_libs()
    return info()


def info():
    import platform
    import sysconfig
    return json.dumps({
        "python": platform.python_version(),
        "implementation": platform.python_implementation(),
        "platform": sysconfig.get_platform(),
        "executable": sys.executable,
        "site": SITE,
    })


# ---------------------------------------------------------------- running code

def _drop_local_modules(workdir):
    workdir = os.path.realpath(workdir)
    for name, mod in list(sys.modules.items()):
        f = getattr(mod, "__file__", None)
        if f and os.path.realpath(f).startswith(workdir + os.sep):
            sys.modules.pop(name, None)


def _format_tb(etype, value, tb, filename):
    """Traceback without PyRun's own frames. Returns (text, user_line)."""
    frames = traceback.extract_tb(tb)
    mine = ("pyrun_core.py", "pyrun_core.pyc")
    frames = [f for f in frames if os.path.basename(f.filename) not in mine]
    user_line = None
    for f in frames:
        if f.filename == filename:
            user_line = f.lineno
    if isinstance(value, SyntaxError) and value.filename == filename:
        user_line = value.lineno
    lines = []
    if frames:
        lines.append("Traceback (most recent call last):\n")
        lines.extend(traceback.format_list(frames))
    lines.extend(traceback.format_exception_only(etype, value))
    return "".join(lines), user_line


def run_code(code, filename, workdir, sink):
    """Execute code as __main__. Blocks until done. Returns a JSON result."""
    with _run_lock:
        _run.update(ident=threading.get_ident(), stop=False, sink=sink)
        while not _input_q.empty():
            with contextlib.suppress(queue.Empty):
                _input_q.get_nowait()
        out, err = _SinkWriter(sink, False), _SinkWriter(sink, True)
        _writers.extend([out, err])
        _default["out"], _default["err"] = out, err
        _tls.out = _tls.err = None

        old_cwd = os.getcwd()
        old_argv = sys.argv
        status, user_line = 0, None
        t0 = time.monotonic()
        try:
            os.makedirs(workdir, exist_ok=True)
            os.chdir(workdir)
            sys.argv = [filename]
            _drop_local_modules(workdir)
            sys.path.insert(0, workdir)
            g = {"__name__": "__main__", "__file__": filename,
                 "__builtins__": builtins, "__package__": None, "__spec__": None}
            import linecache
            linecache.cache[filename] = (len(code), None, code.splitlines(True), filename)
            try:
                compiled = compile(code, filename, "exec", dont_inherit=True)
                exec(compiled, g)
            except SystemExit as e:
                c = e.code
                if c is None:
                    status = 0
                elif isinstance(c, int):
                    status = c
                else:
                    sys.stderr.write(str(c) + "\n")
                    status = 1
            except KeyboardInterrupt:
                sys.stderr.write("\nKeyboardInterrupt\n")
                status = 130
            except BaseException:
                text, user_line = _format_tb(*sys.exc_info(), filename)
                sys.stderr.write(text)
                status = 1
            with contextlib.suppress(BaseException):
                _dump_figures()
        finally:
            with contextlib.suppress(BaseException):
                sys.stdout.flush()
                sys.stderr.flush()
            with contextlib.suppress(ValueError):
                sys.path.remove(workdir)
            with contextlib.suppress(Exception):
                os.chdir(old_cwd)
            sys.argv = old_argv
            out.flush()
            err.flush()
            _run.update(ident=None, stop=False)
        return json.dumps({"status": status, "line": user_line,
                           "elapsed": round(time.monotonic() - t0, 3)})


# ---------------------------------------------------------------- pip

_pip_lock = threading.Lock()


def _inprocess_subprocess(cmd, cwd=None, extra_environ=None, unset_environ=(),
                          **_ignored):
    """Run `[sys.executable, script_or_-m, ...]` inside this interpreter.
    Mirrors what pip expects from call_subprocess: returns combined output,
    raises InstallationSubprocessError on failure."""
    from pip._internal.exceptions import InstallationSubprocessError

    cmd = [str(c) for c in cmd]
    if not cmd or cmd[0] != sys.executable:
        raise InstallationSubprocessError(
            command_description=" ".join(cmd), exit_code=127, output_lines=None)
    args = cmd[1:]

    saved_env = dict(os.environ)
    saved_path = sys.path[:]
    saved_argv = sys.argv
    saved_cwd = os.getcwd()
    saved_mods = set(sys.modules)
    buf = io.StringIO()
    code = 0

    class _Tee(io.TextIOBase):
        def write(self, s):
            buf.write(s)
            return len(s)

        def isatty(self):
            return False

    saved_tls = (getattr(_tls, "out", None), getattr(_tls, "err", None))
    tee = _Tee()
    _tls.out = _tls.err = tee
    try:
        for k in unset_environ or ():
            os.environ.pop(k, None)
        if extra_environ:
            os.environ.update({k: str(v) for k, v in extra_environ.items()})
        if cwd:
            os.chdir(cwd)
        # Emulate PYTHONPATH (+ sitecustomize used by pip's isolated builds).
        pp = [p for p in os.environ.get("PYTHONPATH", "").split(os.pathsep) if p]
        for p in reversed(pp):
            sys.path.insert(0, p)
        for p in pp:
            sc = os.path.join(p, "sitecustomize.py")
            if os.path.exists(sc):
                with open(sc) as f:
                    exec(compile(f.read(), sc, "exec"), {"__name__": "sitecustomize"})
        if args and args[0] == "-m":
            sys.argv = [args[1]] + args[2:]
            runpy.run_module(args[1], run_name="__main__", alter_sys=True)
        elif args and args[0] == "-c":
            sys.argv = ["-c"] + args[2:]
            exec(compile(args[1], "<string>", "exec"), {"__name__": "__main__"})
        else:
            sys.argv = args
            sys.path.insert(0, os.path.dirname(os.path.abspath(args[0])))
            runpy.run_path(args[0], run_name="__main__")
    except SystemExit as e:
        code = e.code if isinstance(e.code, int) else (0 if e.code is None else 1)
        if not isinstance(e.code, (int, type(None))):
            buf.write(str(e.code) + "\n")
    except BaseException:
        buf.write(traceback.format_exc())
        code = 1
    finally:
        _tls.out, _tls.err = saved_tls
        os.environ.clear()
        os.environ.update(saved_env)
        sys.path[:] = saved_path
        sys.argv = saved_argv
        with contextlib.suppress(Exception):
            os.chdir(saved_cwd)
        for m in set(sys.modules) - saved_mods:
            if not m.startswith("pip"):
                sys.modules.pop(m, None)
    output = buf.getvalue()
    if code != 0:
        sys.stderr.write(output)
        raise InstallationSubprocessError(
            command_description=" ".join(os.path.basename(a) for a in args[:3]),
            exit_code=code, output_lines=None)
    return output


def _patch_pip():
    import pip._internal.utils.subprocess as sp
    import pip._internal.build_env.installer as inst
    sp.call_subprocess = _inprocess_subprocess
    inst.call_subprocess = _inprocess_subprocess
    # pip blocks/warns on imports after an install (process-wide audit hook).
    # PyRun keeps pip and user packages apart, and user code may be running
    # in parallel, so switch that policy off.
    try:
        import pip._internal.commands.install as ic
        ic._check_import = lambda module: None
    except Exception:
        pass


def pip_main(args, sink):
    """Run pip with a list of arguments. Returns exit code."""
    with _pip_lock:
        pair = _bind_thread(sink)
        try:
            from pip._internal.cli.main import main as _pip
            _patch_pip()
            # a fresh logging setup per run
            import logging
            for h in list(logging.getLogger().handlers):
                logging.getLogger().removeHandler(h)
            code = _pip(list(args))
            importlib_invalidate()
            _preload_native_libs()
            return int(code or 0)
        except SystemExit as e:
            return e.code if isinstance(e.code, int) else 1
        except BaseException:
            sys.stderr.write(traceback.format_exc())
            return 1
        finally:
            _unbind_thread(pair)


def importlib_invalidate():
    import importlib
    importlib.invalidate_caches()


def install_args(specs, upgrade=True, use_chaquo=True, extra=""):
    args = ["install", "--target", SITE, "--progress-bar", "off",
            "--use-deprecated=legacy-certs", "--use-feature=inprocess-build-deps",
            "--prefer-binary"]
    if upgrade:
        args.append("--upgrade")
    if use_chaquo:
        args += ["--extra-index-url", CHAQUO_INDEX]
    if extra.strip():
        args += extra.split()
    args += list(specs)
    return args


def pip_install(spec, upgrade, use_chaquo, sink):
    return pip_main(install_args(spec.split(), upgrade, use_chaquo), sink)


def pip_command(command_line, sink):
    import shlex
    parts = shlex.split(command_line)
    if parts and parts[0] in ("pip", "pip3"):
        parts = parts[1:]
    if parts and parts[0] == "install" and "--target" not in parts and "-t" not in parts:
        parts = install_args(parts[1:], False, True)
    elif parts and parts[0] == "uninstall":
        names = [p for p in parts[1:] if not p.startswith("-")]
        return pip_uninstall(" ".join(names), sink)
    if parts and parts[0] in ("list", "freeze") and "--path" not in parts:
        parts += ["--path", SITE]
    return pip_main(parts, sink)


def pip_uninstall(names, sink):
    """pip can't uninstall from a --target dir reliably; remove files using RECORD."""
    from importlib.metadata import distributions
    pair = _bind_thread(sink)
    try:
        code = 0
        for name in names.split():
            norm = name.lower().replace("_", "-")
            found = None
            for d in distributions(path=[SITE]):
                if (d.metadata["Name"] or "").lower().replace("_", "-") == norm:
                    found = d
                    break
            if found is None:
                sys.stderr.write("Not installed: %s\n" % name)
                code = 1
                continue
            removed = 0
            dname, dver = found.metadata["Name"], found.version
            for f in (found.files or []):
                p = os.path.normpath(os.path.join(SITE, str(f)))
                if p.startswith(SITE) and os.path.isfile(p):
                    with contextlib.suppress(OSError):
                        os.remove(p)
                        removed += 1
            info_dir = str(found._path)
            shutil.rmtree(info_dir, ignore_errors=True)
            # tidy empty dirs
            for root, dirs, files in os.walk(SITE, topdown=False):
                if root != SITE and not os.listdir(root):
                    with contextlib.suppress(OSError):
                        os.rmdir(root)
            for m in list(sys.modules):
                if m.split(".")[0].lower().replace("_", "-") == norm:
                    sys.modules.pop(m, None)
            sys.stdout.write("Uninstalled %s %s (%d files)\n"
                             % (dname, dver, removed))
        importlib_invalidate()
        return code
    finally:
        _unbind_thread(pair)


def list_packages():
    from importlib.metadata import distributions
    seen = {}
    for d in distributions(path=[SITE]):
        name = d.metadata["Name"]
        if name and name.lower() not in seen:
            summary = d.metadata["Summary"] or ""
            seen[name.lower()] = {"name": name, "version": d.version, "summary": summary}
    return json.dumps(sorted(seen.values(), key=lambda x: x["name"].lower()))


def bundled_packages():
    from importlib.metadata import distributions
    out = []
    for d in distributions(path=[BOOT]):
        out.append({"name": d.metadata["Name"], "version": d.version})
    return json.dumps(sorted(out, key=lambda x: x["name"].lower()))
