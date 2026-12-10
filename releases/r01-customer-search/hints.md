## Where to look

Every search is a single statement, and so is the tickets tab. Search by email, by phone, by name with and
without a country, open a tickets tab, then compare the requests in the lab panel: which ones read
thousands of pages for a handful of rows?

## What to look at in the plan

For each slow statement: is there an `Index Cond` at all? For the name search without a country, the plan
does use `customers_country_name_idx` — look at how: does it start at one place in the index, or does it read
all of it?

## Which part of the book

Chapter 2, *Concatenated Keys*: an index on `(a, b, c)` helps a search on `a`, on `a` and `b`, on all three —
not on `b` and `c` without `a`. And *Primary Keys*: an exact match on a column without an index reads the table.

## What to change

Email and phone need an index each. The name search needs an index that starts with the name columns; think
about whether the analytics index could start with them too, and what the country search would then use.
The tickets tab filters on two columns and sorts on a third: an index on all three in the right order lets it
read just the 20 rows it shows.
