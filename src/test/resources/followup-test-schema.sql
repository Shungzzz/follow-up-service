--===============================
-- CUSTOMERS TABLE
--===============================

CREATE TABLE customers(
    customer_id BIGINT NOT NULL AUTO_INCREMENT,
    first_name VARCHAR(100) NOT NULL,
    last_name VARCHAR(100) NOT NULL,
    email VARCHAR(255) DEFAULT NULL,
    phone VARCHAR(25) DEFAULT NULL,
    date_of_birth DATE DEFAULT NULL,
    stats VARCHAR(20) DEFAULT 'ACTIVE',

    cerated_at TIMESTAMP NULL
        DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NULL
        DEFAULT CURRENT_TIMESTAMP
        ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (customer_id),
    UNIQUE KEY email (email),

    KEY idx_customer_name (last_name, first_name),
    KEY idx_customer_phone (phone),
    KEY idx_customer_status (stats)
) ENGINE=InnoDB
DEFAULT CHARSET= utf8mb4
COLLATE=utf8mb4_0900_ai_ci;

--====================================
-- TEST CUSTOMER DATA
--====================================

INSERT INTO customers(
    customer_id,
    first_name,
    last_name,
    email,
    phone,
    date_of_birth,
    stats
)
VALUES
    (1, 'John', 'Smith',
         'john@example.com',
         '555-0101', '1985-05-15', 'ACTIVE'),

    (2, 'Jane', 'Doe',
        'jane@example.com',
        '555-0102', '1990-08-20', 'INACTIVE'),

    (3, 'Test', 'Customer',
        'test@example.com',
        '555-0103', '1980-01-15', 'ACTIVE'),

    (4, 'Robert', 'Jones',
        'robert@example.com',
        '555-0104', '1975-03-10', 'ACTIVE');

--========================================
--FOLLOW-UP TASK TABLE
--========================================

CREATE TABLE follow_up_tasks(
    task_id INT NOT NULL AUTO_INCREMENT,
    customer_id BIGINT NOT NULL,
    reason VARCHAR(500) NOT NULL,
    severity VARCHAR(20) NOT NULL,
    recommended_action VARCHAR(50) NOT NULL,
    stats VARCHAR(30) NOT NULL,

    cerated_at TIMESTAMP NULL
    DEFAULT CURRENT_TIMESTAMP,

    updated_at TIMESTAMP NULL
    DEFAULT CURRENT_TIMESTAMP
    ON UPDATE CURRENT_TIMESTAMP,

    PRIMARY KEY (task_id),

    KEY fk_follow_up_customer (customer_id),

    CONSTRAINT fk_follow_up_customer
        FOREIGN KEY (customer_id)
        REFERENCES customers (customer_id)

) ENGINE=InnoDB
DEFAULT CHARSET=utf8mb4
COLLATE=utf8mb4_0900_ai_ci;