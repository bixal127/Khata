# Khata

A small web app that replaces the notebook a shop uses for udhaar (credit).
The shopkeeper records goods given on credit and payments received, and always knows who owes what.

**Live:** https://khata-teal-omega.vercel.app (the first page can take about 10 seconds, because the free server sleeps when nobody uses it)

**Demo login:** `demo@example.com` / `demo1234`. Every visitor shares it, so please do not enter real details. It starts fresh every day.

| Landing page | Dashboard | Customer | Customer's private link |
|---|---|---|---|
| ![Landing page](docs/screenshots/landing.png) | ![Dashboard](docs/screenshots/dashboard.png) | ![Customer page](docs/screenshots/customer.png) | ![Private link page](docs/screenshots/customer-link.png) |

## What it does

- One account per shop: sign up, log in, log out
- Customers: add, edit, and search by name or phone
- Entries: udhaar given or payment received, with amount, date and an optional note
- Reverse a wrong entry
- Current balance and full history, with the balance after every entry
- Dashboard: total owed to the shop, money collected today, and the five customers who owe the most
- PDF statement for a customer and a range of dates, in English, with Nepali names printed correctly
- A private read-only link for a customer, which the shopkeeper can turn on, replace or turn off

## Built with

Java 25, Spring Boot 4.2, Spring MVC, Thymeleaf, Bootstrap 5.3, Spring Security, Spring Data JPA, Flyway,
Spring Session JDBC and OpenPDF. MariaDB on a developer's computer, Neon Postgres when hosted on Vercel.

## Design decisions

**Entries are never edited or deleted.** A khata is a record both sides must trust. A mistake is fixed by a
reversing entry: the opposite type, the same amount, pointing at the original. A unique constraint on
`reversal_of` means an entry can be reversed only once, even when two requests arrive together.

**The balance is never stored.** It is always the sum of udhaar minus the sum of payments, calculated in the
database. A stored balance can become wrong; a calculated one cannot disagree with the entries. The customer list
gets all its balances in one query, and the history uses a window function for the balance after each entry.

**Money is `BigDecimal` and `DECIMAL(12,2)`.** `double` cannot hold 0.10 exactly, so sums would slowly drift.

**A shop can only reach its own data.** Every customer and entry is loaded by its id *and* the shop's id, and the
shop comes from the login, never from a form or an address. Another shop's id gives the same 404 as an id that does
not exist, so nobody can find out which ids are in use.

**The demo shop resets itself, without a timer.** The free server sleeps when nobody uses it, so a job at midnight might
not run. Instead, the first demo login of each day in Nepal puts the demo data back, in one transaction. This is the only
code that deletes entries, and it can only reach the demo shop.

**Submitting a form twice saves one entry.** The form carries a random key made when the page opens, and the
database has a unique constraint on it. When the second request fails, the app shows the entry that was already saved.
The error is caught outside the failed transaction, because Postgres refuses every query inside one.

**"Today" means today in Nepal.** The hosted server runs in UTC, where it is still yesterday until 5:45 in the morning
in Nepal. All code takes the date from one injected `Clock`, and tests use a fixed one.

**The private link is a secret, not a login.** Its token is 32 bytes from `SecureRandom`. The page shows the shop's
name, the customer's name, the balance and the history, never the phone or address, and it tells search engines to
stay away. The token is stored as plain text because the shopkeeper must be able to copy the link again.

## Run it on your computer

You need JDK 25 and MariaDB (for example from XAMPP). Maven is included.

1. Start MariaDB. In XAMPP, start **MySQL** in the control panel.
2. Run `./mvnw spring-boot:run` (on Windows `.\mvnw spring-boot:run`).
3. Open http://localhost:8082. The database, its tables and the demo shop are created automatically.

| Variable | Default | Purpose |
|---|---|---|
| `DB_URL`, `DB_USERNAME`, `DB_PASSWORD` | XAMPP's MariaDB, `root`, empty | Database connection |
| `SPRING_PROFILES_ACTIVE` | `mariadb` | Use `postgres` for Postgres |
| `DEMO_ENABLED` | `true` | Add the demo shop and show its login |
| `PORT` | `8082` | Port of the web server |

## Tests

`./mvnw test` needs MariaDB running. The tests use their own database, `khata_test`.

They run against a real database and through the real security rules: balances, reversals, double submits (also five at
the same moment), refused amounts and dates, statements, private links, and one shop trying to reach another shop's data.

To run the same tests on Postgres, set `SPRING_PROFILES_ACTIVE=postgres`, `TEST_DB_URL`, `DB_USERNAME` and `DB_PASSWORD`.

## Hosting

Vercel builds `Dockerfile.vercel` and runs it as a container (framework preset "Container" in the project settings), with a Neon Postgres database. The `postgres` profile reads
the `PG...` variables that Neon adds to the Vercel project. Postgres has its own copy of the migrations in
`db/migration-postgresql`; every change to the tables goes into both folders. Every push to `main` deploys.

## Known limits

- Visitors share the demo shop, so during the day they see each other's changes.
- There is no way to reset a forgotten password.

## Later

Bikram Sambat dates, Nepali language, due dates and an overdue list, reminders, monthly charts.

## Licence of the font

The PDF uses [Mukta](https://github.com/EkType/Mukta) by Ek Type, under the SIL Open Font License
(`src/main/resources/fonts/Mukta-OFL.txt`).

---

Made by [Bishal Lamichhane](https://www.bishallamichhane.name.np)
