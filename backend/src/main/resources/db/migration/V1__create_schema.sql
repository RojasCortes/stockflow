CREATE TABLE users (
    id            BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name          VARCHAR(120) NOT NULL,
    email         VARCHAR(254) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    role          VARCHAR(20)  NOT NULL,
    active        BOOLEAN      NOT NULL DEFAULT TRUE,
    CONSTRAINT ck_users_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_users_role CHECK (role IN ('ADMIN', 'EMPLOYEE'))
);
CREATE UNIQUE INDEX uq_users_email ON users (lower(email));

CREATE TABLE categories (
    id   BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name VARCHAR(80) NOT NULL,
    CONSTRAINT ck_categories_name CHECK (btrim(name) <> '')
);
CREATE UNIQUE INDEX uq_categories_name ON categories (lower(name));

CREATE TABLE customers (
    id       BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    name     VARCHAR(120) NOT NULL,
    email    VARCHAR(254),
    document VARCHAR(40),
    CONSTRAINT uq_customers_document UNIQUE (document),
    CONSTRAINT ck_customers_name CHECK (btrim(name) <> '')
);

CREATE TABLE products (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    category_id BIGINT         NOT NULL,
    sku         VARCHAR(40)    NOT NULL,
    name        VARCHAR(160)   NOT NULL,
    price       NUMERIC(12, 2) NOT NULL,
    cost        NUMERIC(12, 2) NOT NULL,
    stock       INTEGER        NOT NULL DEFAULT 0,
    min_stock   INTEGER        NOT NULL DEFAULT 0,
    -- Products are deactivated, not deleted, so past sales keep their reference.
    active      BOOLEAN        NOT NULL DEFAULT TRUE,
    CONSTRAINT fk_products_category FOREIGN KEY (category_id) REFERENCES categories (id),
    CONSTRAINT ck_products_sku CHECK (btrim(sku) <> ''),
    CONSTRAINT ck_products_name CHECK (btrim(name) <> ''),
    CONSTRAINT ck_products_price CHECK (price >= 0),
    CONSTRAINT ck_products_cost CHECK (cost >= 0),
    CONSTRAINT ck_products_stock CHECK (stock >= 0),
    CONSTRAINT ck_products_min_stock CHECK (min_stock >= 0)
);
CREATE UNIQUE INDEX uq_products_sku ON products (lower(sku));
CREATE INDEX ix_products_category ON products (category_id);

CREATE TABLE sales (
    id          BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    -- Null for walk-in sales without a registered customer.
    customer_id BIGINT,
    user_id     BIGINT         NOT NULL,
    total       NUMERIC(14, 2) NOT NULL,
    status      VARCHAR(20)    NOT NULL DEFAULT 'COMPLETED',
    created_at  TIMESTAMPTZ    NOT NULL DEFAULT now(),
    CONSTRAINT fk_sales_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_sales_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT ck_sales_total CHECK (total >= 0),
    CONSTRAINT ck_sales_status CHECK (status IN ('COMPLETED', 'CANCELLED'))
);
CREATE INDEX ix_sales_customer ON sales (customer_id);
CREATE INDEX ix_sales_user ON sales (user_id);
CREATE INDEX ix_sales_created_at ON sales (created_at);

CREATE TABLE sale_items (
    id         BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    sale_id    BIGINT         NOT NULL,
    product_id BIGINT         NOT NULL,
    quantity   INTEGER        NOT NULL,
    -- Price at the time of the sale; later product price changes do not affect it.
    unit_price NUMERIC(12, 2) NOT NULL,
    subtotal   NUMERIC(14, 2) NOT NULL,
    CONSTRAINT fk_sale_items_sale FOREIGN KEY (sale_id) REFERENCES sales (id),
    CONSTRAINT fk_sale_items_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT uq_sale_items_sale_product UNIQUE (sale_id, product_id),
    CONSTRAINT ck_sale_items_quantity CHECK (quantity > 0),
    CONSTRAINT ck_sale_items_unit_price CHECK (unit_price >= 0),
    CONSTRAINT ck_sale_items_subtotal CHECK (subtotal = quantity * unit_price)
);
CREATE INDEX ix_sale_items_product ON sale_items (product_id);

CREATE TABLE stock_movements (
    id           BIGINT GENERATED ALWAYS AS IDENTITY PRIMARY KEY,
    product_id   BIGINT      NOT NULL,
    user_id      BIGINT      NOT NULL,
    type         VARCHAR(20) NOT NULL,
    -- Signed change in stock: positive adds units, negative removes them.
    quantity     INTEGER     NOT NULL,
    -- Sale that caused the movement; null for manual movements.
    reference_id BIGINT,
    created_at   TIMESTAMPTZ NOT NULL DEFAULT now(),
    CONSTRAINT fk_stock_movements_product FOREIGN KEY (product_id) REFERENCES products (id),
    CONSTRAINT fk_stock_movements_user FOREIGN KEY (user_id) REFERENCES users (id),
    CONSTRAINT fk_stock_movements_sale FOREIGN KEY (reference_id) REFERENCES sales (id),
    CONSTRAINT ck_stock_movements_type CHECK (type IN ('IN', 'OUT', 'ADJUSTMENT')),
    CONSTRAINT ck_stock_movements_quantity CHECK (
        quantity <> 0
        AND (type <> 'IN' OR quantity > 0)
        AND (type <> 'OUT' OR quantity < 0)
    )
);
CREATE INDEX ix_stock_movements_product_created ON stock_movements (product_id, created_at);
CREATE INDEX ix_stock_movements_user ON stock_movements (user_id);
CREATE INDEX ix_stock_movements_reference ON stock_movements (reference_id);
