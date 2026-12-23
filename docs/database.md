# Database

The schema is defined by the Flyway migrations in [`backend/src/main/resources/db/migration`](../backend/src/main/resources/db/migration). Applied migrations are never edited; every change is a new file.

```mermaid
erDiagram
  users ||--o{ sales : registers
  users ||--o{ stock_movements : records
  categories ||--o{ products : groups
  customers |o--o{ sales : buys
  sales ||--o{ sale_items : contains
  products ||--o{ sale_items : "sold as"
  products ||--o{ stock_movements : tracks
  sales |o--o{ stock_movements : causes

  users {
    bigint id PK
    varchar name
    varchar email UK
    varchar password_hash
    varchar role "ADMIN, EMPLOYEE"
    boolean active
  }
  categories {
    bigint id PK
    varchar name UK
  }
  customers {
    bigint id PK
    varchar name
    varchar email "optional"
    varchar document UK "optional"
  }
  products {
    bigint id PK
    bigint category_id FK
    varchar sku UK
    varchar name
    numeric price
    numeric cost
    integer stock
    integer min_stock
    boolean active
  }
  sales {
    bigint id PK
    bigint customer_id FK "optional"
    bigint user_id FK
    numeric total
    varchar status "COMPLETED, CANCELLED"
    timestamptz created_at
  }
  sale_items {
    bigint id PK
    bigint sale_id FK
    bigint product_id FK
    integer quantity
    numeric unit_price
    numeric unit_cost
    numeric subtotal
  }
  stock_movements {
    bigint id PK
    bigint product_id FK
    bigint user_id FK
    varchar type "IN, OUT, ADJUSTMENT"
    integer quantity "signed"
    bigint reference_id FK "sale, optional"
    varchar note "optional"
    timestamptz created_at
  }
```

## Design decisions

- **Money is `NUMERIC`**, never floating point.
- **Stock cannot go below zero.** A `CHECK` constraint backs up the application rule.
- **Movement quantities are signed.** `IN` adds, `OUT` removes and `ADJUSTMENT` does either, so a product's movements can be summed to audit its stock.
- **Sale items store their own unit price**, so later price changes do not alter past sales.
- **Products are deactivated, not deleted.** Foreign keys prevent removing anything a sale refers to.
- **Emails, SKUs and category names are unique regardless of case.**
- **Sales may have no customer**, to allow walk-in purchases.

The database does not check that a sale's total equals the sum of its items, or that a product's stock equals the sum of its movements. The API keeps them in step: `InventoryService` is the only code that changes stock, and it locks the product and records the movement in the same transaction.

The `demo_data` table, left out of the diagram, marks a database whose contents were created by the [demo mode](deployment.md#demo-mode).
