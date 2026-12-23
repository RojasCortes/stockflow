-- Cost at the time of the sale, so changing a product's cost does not rewrite past profit.
-- Earlier sales did not record it; the current cost is the closest figure there is.
ALTER TABLE sale_items ADD COLUMN unit_cost NUMERIC(12, 2);
UPDATE sale_items SET unit_cost = products.cost FROM products WHERE products.id = sale_items.product_id;
ALTER TABLE sale_items ALTER COLUMN unit_cost SET NOT NULL;
ALTER TABLE sale_items ADD CONSTRAINT ck_sale_items_unit_cost CHECK (unit_cost >= 0);
