# Lists | Ordered, changeable collections

nums = [5, 3, 8, 1]
print(nums, len(nums))

nums.append(10)        # add to end
nums.insert(0, 99)     # add at position
nums.remove(3)         # remove by value
last = nums.pop()      # remove and return last
print(nums, "popped", last)

print(nums[0], nums[-1], nums[1:3])
nums[0] = 0            # change an item
print(nums)

print(sorted(nums), sorted(nums, reverse=True))
nums.sort()
print("sorted in place:", nums)
print(sum(nums), max(nums), min(nums))
print(8 in nums, nums.index(8))

# Loop over a list
total = 0
for n in nums:
    total += n
print("total", total)

# Lists can hold anything, even other lists
grid = [[1, 2], [3, 4]]
print(grid[1][0])

# Copy vs same list
a = [1, 2]
b = a          # same list!
c = a.copy()   # a new list
a.append(3)
print(a, b, c)
