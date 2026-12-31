-- utf8mb4 is set on every table so that Nepali names are stored correctly.

CREATE TABLE shops (
    id            BIGINT AUTO_INCREMENT PRIMARY KEY,
    shop_name     VARCHAR(100) NOT NULL,
    owner_name    VARCHAR(100) NOT NULL,
    email         VARCHAR(150) NOT NULL,
    password_hash VARCHAR(100) NOT NULL,
    created_at    DATETIME     NOT NULL,
    CONSTRAINT uk_shops_email UNIQUE (email)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE TABLE customers (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    shop_id     BIGINT       NOT NULL,
    name        VARCHAR(100) NOT NULL,
    phone       VARCHAR(20),
    address     VARCHAR(200),
    -- NULL = link is off. ascii_bin makes the comparison case-sensitive: "aB" is not "ab".
    share_token VARCHAR(64) CHARACTER SET ascii COLLATE ascii_bin,
    created_at  DATETIME     NOT NULL,
    CONSTRAINT uk_customers_share_token UNIQUE (share_token),
    CONSTRAINT fk_customers_shop FOREIGN KEY (shop_id) REFERENCES shops (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

-- Entries are only ever inserted, never updated or deleted.
CREATE TABLE entries (
    id          BIGINT AUTO_INCREMENT PRIMARY KEY,
    shop_id     BIGINT         NOT NULL,
    customer_id BIGINT         NOT NULL,
    type        VARCHAR(10)    NOT NULL,
    amount      DECIMAL(12, 2) NOT NULL,
    entry_date  DATE           NOT NULL,
    note        VARCHAR(200),
    -- The entry this one cancels. UNIQUE means an entry can be reversed only once.
    reversal_of BIGINT,
    -- Random key from the form. UNIQUE per shop means a double submit saves one entry.
    request_key VARCHAR(36)    NOT NULL,
    created_at  DATETIME       NOT NULL,
    CONSTRAINT ck_entries_type CHECK (type IN ('CREDIT', 'PAYMENT')),
    CONSTRAINT ck_entries_amount CHECK (amount > 0),
    CONSTRAINT uk_entries_reversal_of UNIQUE (reversal_of),
    CONSTRAINT uk_entries_request_key UNIQUE (shop_id, request_key),
    CONSTRAINT fk_entries_shop FOREIGN KEY (shop_id) REFERENCES shops (id),
    CONSTRAINT fk_entries_customer FOREIGN KEY (customer_id) REFERENCES customers (id),
    CONSTRAINT fk_entries_reversal_of FOREIGN KEY (reversal_of) REFERENCES entries (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_unicode_ci;

CREATE INDEX idx_entries_customer_date ON entries (customer_id, entry_date, id);
