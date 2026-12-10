## Where to look

The page runs three statements. Open the request in the lab panel and compare them: one or two of them cost
thousands of times more than the third.

## What to look at in the plan

Look at how the expensive statement reaches the rows of one customer. How many rows does it read, and how many
does it throw away (`Rows Removed by Filter`)?

## Which part of the book

Chapter 1: a table has no order the database can use to find one customer's rows. Only an index has one.

## What to change

The statements filter `orders` by `customer_id`, and `orders` has no index that starts with that column.
Create one in a migration under `db/solution`.
