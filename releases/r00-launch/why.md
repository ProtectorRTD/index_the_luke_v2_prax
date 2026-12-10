# R0 Launch: write-up

## What was wrong

The customer page runs three statements. The first finds the customer by primary key and costs 3 pages.
The other two look up the customer's orders:

```sql
SELECT id, status, created_at, total FROM orders
WHERE customer_id = ? ORDER BY created_at DESC, id DESC LIMIT 20;

SELECT count(*), coalesce(sum(total), 0) FROM orders
WHERE customer_id = ? AND status = 'delivered';
```

`orders` has no index that starts with `customer_id`, so each of them is a `Seq Scan` over all
1 000 000 orders: about 10 300 pages, `Rows Removed by Filter: 999 501` for a customer with 499 orders.
Two of them per page: about 20 600 pages per request, whoever the customer is.

## The reference fix

```sql
CREATE INDEX orders_customer_id_created_at_idx ON orders (customer_id, created_at);
```

About 139 pages per request instead of 20 611, score 1 391.

- The newest 20 orders: the index finds the customer's entries and returns them already sorted by
  `created_at`; the scan reads them backwards and stops after 20 rows (`Index Scan Backward`, no sort).
- The spending total still visits every order of the customer in the table, because `status` and `total`
  are not in the index. For a big customer that is ~500 table pages. That is most of what is left.

## Other solutions that pass

| Index | Pages per request | Why |
| --- | --- | --- |
| `(customer_id)` | ~138 | the total dominates; the newest 20 need a sort of the customer's orders, which is cheap at 500 rows |
| `(customer_id, created_at)` | ~139 | the reference: no sort for the list |
| `(customer_id, status, total)` | ~75 | the total becomes an Index Only Scan; the list still reads all the customer's orders and sorts |

Chapter 5 (*Clustering Data*) shows how to serve both statements from the index alone; R6 comes back to it.

## In production

This is the most common missing index there is: a foreign key without an index. PostgreSQL creates an index
for a primary key and for a unique constraint, never for a foreign key. Any "all X of this Y" page needs one.
