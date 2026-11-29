-- Money received for bookings. Each row is one payment: taken at the studio or made online.
CREATE TABLE payments (
    id             BIGINT        NOT NULL AUTO_INCREMENT,
    created_at     DATETIME(6)   NOT NULL,
    updated_at     DATETIME(6)   NOT NULL,
    appointment_id BIGINT        NOT NULL,
    amount         DECIMAL(10,2) NOT NULL,
    method         VARCHAR(20)   NOT NULL,
    paid_at        DATETIME(6)   NOT NULL,
    PRIMARY KEY (id),
    -- The payments of one booking
    INDEX idx_payments_appointment (appointment_id),
    -- Revenue per month is grouped by the payment date
    INDEX idx_payments_paid_at (paid_at),
    CONSTRAINT chk_payments_amount CHECK (amount > 0),
    -- CASH, UPI and CARD are taken at the studio; ONLINE is paid through the website
    CONSTRAINT chk_payments_method CHECK (method IN ('CASH', 'UPI', 'CARD', 'ONLINE')),
    CONSTRAINT fk_payments_appointment FOREIGN KEY (appointment_id) REFERENCES appointments (id)
) DEFAULT CHARSET = utf8mb4 COLLATE = utf8mb4_0900_ai_ci;

-- What each booking has been paid so far, next to its total, so booking lists show it without adding up payments
ALTER TABLE appointments
    ADD COLUMN amount_paid DECIMAL(10,2) NOT NULL DEFAULT 0;
