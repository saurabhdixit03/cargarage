-- Online deposits: a new booking asks for a deposit, paid through the payment gateway and
-- given back automatically if the booking is rejected or cancelled.
-- One change per statement, so each runs the same way on MySQL and TiDB.

-- Fixed when the booking is made. Bookings made before deposits keep 0: they need no deposit.
ALTER TABLE appointments ADD COLUMN deposit_amount DECIMAL(10,2) NOT NULL DEFAULT 0;
-- The gateway's order for the deposit, so paying again reuses it instead of creating a second one
ALTER TABLE appointments ADD COLUMN deposit_order_id VARCHAR(40) NULL;
-- Money given back for this booking
ALTER TABLE appointments ADD COLUMN amount_refunded DECIMAL(10,2) NOT NULL DEFAULT 0;

-- For online payments: the gateway's ids for the payment and its refund, and when it was refunded
ALTER TABLE payments ADD COLUMN gateway_payment_id VARCHAR(40) NULL;
ALTER TABLE payments ADD COLUMN gateway_refund_id VARCHAR(40) NULL;
ALTER TABLE payments ADD COLUMN refunded_at DATETIME(6) NULL;
-- One row per gateway payment, so confirming the same payment twice can't record it twice
CREATE UNIQUE INDEX uk_payments_gateway_payment ON payments (gateway_payment_id);
