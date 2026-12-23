package com.stockflow.demo;

import com.stockflow.users.Role;
import java.math.BigDecimal;
import java.sql.Timestamp;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Fills the database with sample data each time the API starts in demo mode, so whatever visitors
 * change does not last. It writes past dates, which the regular services do not allow, but keeps the
 * same rules: every stock change has a movement and every total matches its items.
 */
@Component
@ConditionalOnProperty("stockflow.demo.enabled")
@Order(Ordered.HIGHEST_PRECEDENCE)
class DemoData implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoData.class);
    private static final int DAYS = 90;

    private static final class Item {
        private final long id;
        private final BigDecimal price;
        private final BigDecimal cost;
        private final int minStock;
        private int stock;

        private Item(long id, BigDecimal price, BigDecimal cost, int minStock) {
            this.id = id;
            this.price = price;
            this.cost = cost;
            this.minStock = minStock;
        }
    }

    private final JdbcTemplate jdbc;
    private final PasswordEncoder passwordEncoder;
    private final DemoSettings settings;

    DemoData(JdbcTemplate jdbc, PasswordEncoder passwordEncoder, DemoSettings settings) {
        this.jdbc = jdbc;
        this.passwordEncoder = passwordEncoder;
        this.settings = settings;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        refuseRealData();
        jdbc.execute("truncate stock_movements, sale_items, sales, customers, products, categories, demo_data "
                + "restart identity");

        long demo = saveUser("Demo Admin", settings.email(), Role.ADMIN);
        long employee = saveUser("Laura Gomez", "laura@example.com", Role.EMPLOYEE);
        List<Item> products = insertProducts();
        List<Long> customers = insertCustomers();
        insertHistory(products, customers, demo, employee);

        jdbc.update("insert into demo_data (seeded_at) values (now())");
        log.info("Demo data restored");
    }

    /** Demo mode deletes data, so it only accepts an empty database or one it filled itself. */
    private void refuseRealData() {
        boolean safe = Boolean.TRUE.equals(jdbc.queryForObject("""
                select exists (select 1 from demo_data)
                    or not exists (select 1 from products union all select 1 from customers
                                   union all select 1 from categories union all select 1 from sales)
                """, Boolean.class));
        if (!safe) {
            throw new IllegalStateException("DEMO_ENABLED is on, but this database has data that demo mode did not "
                    + "create. Turn it off or use an empty database.");
        }
    }

    private long saveUser(String name, String email, Role role) {
        return insert("""
                insert into users (name, email, password_hash, role) values (?, lower(?), ?, ?)
                on conflict (lower(email)) do update
                set name = excluded.name, password_hash = excluded.password_hash, role = excluded.role, active = true
                returning id
                """, name, email, passwordEncoder.encode(settings.password()), role.name());
    }

    private List<Item> insertProducts() {
        String[][] catalog = {
                // category, sku, name, price, cost, minimum stock
                {"Power tools", "PT-DRILL-18", "Cordless drill 18V", "129.90", "82.00", "6"},
                {"Power tools", "PT-GRIND-45", "Angle grinder 4.5 in", "74.50", "46.00", "5"},
                {"Power tools", "PT-SAW-7", "Circular saw 7-1/4 in", "119.00", "76.50", "4"},
                {"Power tools", "PT-SAND-5", "Orbital sander 5 in", "59.90", "35.00", "5"},
                {"Hand tools", "HT-HAM-16", "Claw hammer 16 oz", "18.50", "9.20", "12"},
                {"Hand tools", "HT-SCREW-6", "Screwdriver set, 6 pieces", "22.00", "11.40", "10"},
                {"Hand tools", "HT-WRENCH-10", "Adjustable wrench 10 in", "16.90", "8.30", "10"},
                {"Hand tools", "HT-TAPE-25", "Tape measure 25 ft", "12.50", "5.60", "15"},
                {"Hand tools", "HT-LEVEL-24", "Aluminum level 24 in", "27.90", "14.80", "8"},
                {"Paint", "PA-WHITE-1G", "Interior paint, white, 1 gal", "34.90", "21.50", "12"},
                {"Paint", "PA-GREY-1G", "Interior paint, grey, 1 gal", "36.90", "22.90", "8"},
                {"Paint", "PA-ROLL-9", "Paint roller kit 9 in", "14.90", "6.70", "10"},
                {"Electrical", "EL-CORD-25", "Extension cord 25 ft", "19.90", "10.10", "10"},
                {"Electrical", "EL-LED-4", "LED bulbs 60 W, pack of 4", "11.90", "5.20", "20"},
                {"Safety", "SA-GLOVE-L", "Work gloves, large", "9.90", "3.90", "20"},
                {"Safety", "SA-GLASS-1", "Safety glasses", "7.50", "2.60", "20"},
        };
        List<Item> products = new ArrayList<>();
        for (String[] row : catalog) {
            long category = insert("""
                    with added as (insert into categories (name) values (?) on conflict do nothing returning id)
                    select id from added union all select id from categories where name = ?
                    """, row[0], row[0]);
            BigDecimal price = new BigDecimal(row[3]);
            BigDecimal cost = new BigDecimal(row[4]);
            int minStock = Integer.parseInt(row[5]);
            long id = insert("""
                    insert into products (category_id, sku, name, price, cost, min_stock)
                    values (?, ?, ?, ?, ?, ?) returning id
                    """, category, row[1], row[2], price, cost, minStock);
            products.add(new Item(id, price, cost, minStock));
        }
        return products;
    }

    private List<Long> insertCustomers() {
        String[] names = {"Andes Construction", "Bright Home Repairs", "Carlos Medina", "Diana Torres",
                "Evergreen Property Care", "Harbor Hotel", "Marta Ruiz", "Northside School", "Peak Carpentry",
                "Samuel Ortiz"};
        List<Long> ids = new ArrayList<>();
        for (int i = 0; i < names.length; i++) {
            String email = names[i].toLowerCase(Locale.ROOT).replace(' ', '.') + "@example.com";
            ids.add(insert("insert into customers (name, email, document) values (?, ?, ?) returning id",
                    names[i], email, "C-" + (1001 + i)));
        }
        return ids;
    }

    private void insertHistory(List<Item> products, List<Long> customers, long demo, long employee) {
        // A fixed seed gives the same figures after every restart.
        Random random = new Random(7);
        LocalDate today = LocalDate.now(ZoneOffset.UTC);
        Instant now = Instant.now();
        Instant opening = today.minusDays(DAYS).atTime(8, 0).toInstant(ZoneOffset.UTC);
        for (Item product : products) {
            move(product, demo, "IN", product.minStock * 4, null, "Opening stock", opening);
        }

        for (int day = DAYS - 1; day >= 0; day--) {
            Instant start = today.minusDays(day).atTime(13, 0).toInstant(ZoneOffset.UTC);
            // Deliveries stop a few days before today, which leaves some products low.
            if (day > 5) {
                for (Item product : products) {
                    if (product.stock <= product.minStock) {
                        move(product, employee, "IN", product.minStock * 3, null, "Supplier delivery", start);
                    }
                }
            }
            // Slowly growing sales, so the chart shows a trend.
            int count = 1 + random.nextInt(3 + (DAYS - day) / 25);
            for (int i = 0; i < count; i++) {
                Instant at = start.plus(30L + i * 75L + random.nextInt(60), ChronoUnit.MINUTES);
                if (at.isBefore(now)) {
                    sell(products, customers, random, random.nextInt(3) == 0 ? demo : employee, demo, at);
                }
            }
        }

        Item damaged = products.get(9);
        if (damaged.stock > 2) {
            move(damaged, demo, "ADJUSTMENT", -2, null, "Damaged cans", now);
        }
    }

    private void sell(List<Item> products, List<Long> customers, Random random, long seller, long admin, Instant at) {
        // A weighted draw: the shop keeps more of what sells often, so a high minimum means a popular product.
        Map<Item, Double> draw = new HashMap<>();
        for (Item product : products) {
            draw.put(product, Math.pow(random.nextDouble(), 1.0 / product.minStock));
        }
        List<Item> bought = products.stream().filter(product -> product.stock > 0)
                .sorted(Comparator.comparing(draw::get).reversed())
                .limit(1L + random.nextInt(3)).toList();
        if (bought.isEmpty()) {
            return;
        }
        int[] quantities = bought.stream().mapToInt(product -> 1 + random.nextInt(Math.min(3, product.stock)))
                .toArray();
        BigDecimal total = BigDecimal.ZERO;
        for (int i = 0; i < quantities.length; i++) {
            total = total.add(bought.get(i).price.multiply(BigDecimal.valueOf(quantities[i])));
        }
        boolean cancelled = random.nextInt(25) == 0;
        Long customer = random.nextInt(4) == 0 ? null : customers.get(random.nextInt(customers.size()));
        long sale = insert("""
                insert into sales (customer_id, user_id, total, status, created_at) values (?, ?, ?, ?, ?) returning id
                """, customer, seller, total, cancelled ? "CANCELLED" : "COMPLETED", Timestamp.from(at));
        for (int i = 0; i < quantities.length; i++) {
            Item product = bought.get(i);
            jdbc.update("""
                    insert into sale_items (sale_id, product_id, quantity, unit_price, unit_cost, subtotal)
                    values (?, ?, ?, ?, ?, ?)
                    """, sale, product.id, quantities[i], product.price, product.cost,
                    product.price.multiply(BigDecimal.valueOf(quantities[i])));
            move(product, seller, "OUT", -quantities[i], sale, null, at);
        }
        if (cancelled) {
            for (int i = 0; i < quantities.length; i++) {
                move(bought.get(i), admin, "IN", quantities[i], sale, null, at.plus(10, ChronoUnit.MINUTES));
            }
        }
    }

    private void move(Item product, long user, String type, int quantity, Long sale, String note, Instant at) {
        product.stock += quantity;
        jdbc.update("update products set stock = ? where id = ?", product.stock, product.id);
        jdbc.update("""
                insert into stock_movements (product_id, user_id, type, quantity, reference_id, note, created_at)
                values (?, ?, ?, ?, ?, ?, ?)
                """, product.id, user, type, quantity, sale, note, Timestamp.from(at));
    }

    private long insert(String sql, Object... values) {
        return jdbc.queryForObject(sql, Long.class, values);
    }
}
