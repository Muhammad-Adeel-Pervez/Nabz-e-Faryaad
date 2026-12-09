-- Nabz e Faryaad: clinic management extension (rooms, duties, ...). Each statement ends with a semicolon.
-- The app creates a table here only if it does not exist yet, so old databases keep all their data.

CREATE TABLE ROOM (
    room_id    NUMBER(10)    PRIMARY KEY,
    room_no    VARCHAR2(10)  NOT NULL UNIQUE,
    room_name  VARCHAR2(60)  NOT NULL,
    room_type  VARCHAR2(20)  NOT NULL
               CHECK (room_type IN ('CONSULTATION','TRIAGE','PROCEDURE')),
    floor_no   NUMBER(2)     DEFAULT 0 NOT NULL,
    is_active  NUMBER(1)     DEFAULT 1 NOT NULL
);

CREATE TABLE ROOM_ASSIGNMENT (
    assignment_id  NUMBER(10)  PRIMARY KEY,
    room_id        NUMBER(10)  NOT NULL REFERENCES ROOM(room_id),
    doctor_id      NUMBER(10)  NOT NULL REFERENCES APP_USER(user_id),
    day_code       VARCHAR2(3) NOT NULL
                   CHECK (day_code IN ('MON','TUE','WED','THU','FRI','SAT','SUN')),
    CONSTRAINT uq_room_assign_doctor_day UNIQUE (doctor_id, day_code)
);

CREATE TABLE DUTY (
    duty_id     NUMBER(10)    PRIMARY KEY,
    staff_id    NUMBER(10)    NOT NULL REFERENCES APP_USER(user_id),
    duty_date   DATE          NOT NULL,
    start_time  VARCHAR2(5)   NOT NULL,
    end_time    VARCHAR2(5)   NOT NULL,
    duty_name   VARCHAR2(60)  NOT NULL,
    room_id     NUMBER(10)    REFERENCES ROOM(room_id),
    is_auto     NUMBER(1)     DEFAULT 1 NOT NULL,
    CONSTRAINT uq_duty_staff_start UNIQUE (staff_id, duty_date, start_time)
);

CREATE TABLE MEDICINE (
    medicine_id    NUMBER(10)    PRIMARY KEY,
    medicine_name  VARCHAR2(100) NOT NULL UNIQUE,
    unit_price     NUMBER(8)     NOT NULL CHECK (unit_price >= 0),
    stock_qty      NUMBER(8)     NOT NULL CHECK (stock_qty >= 0),
    reorder_level  NUMBER(6)     DEFAULT 0 NOT NULL CHECK (reorder_level >= 0),
    is_active      NUMBER(1)     DEFAULT 1 NOT NULL
);

CREATE TABLE STOCK_MOVEMENT (
    movement_id  NUMBER(10)    PRIMARY KEY,
    medicine_id  NUMBER(10)    NOT NULL REFERENCES MEDICINE(medicine_id),
    qty_change   NUMBER(8)     NOT NULL,
    reason       VARCHAR2(20)  NOT NULL CHECK (reason IN ('OPENING','RESTOCK','DISPENSED','WRITE_OFF')),
    note         VARCHAR2(200),
    moved_at     TIMESTAMP     NOT NULL,
    user_id      NUMBER(10)    NOT NULL REFERENCES APP_USER(user_id)
);

CREATE TABLE DISPENSING (
    prescription_id  NUMBER(10)  PRIMARY KEY REFERENCES PRESCRIPTION(prescription_id),
    pharmacist_id    NUMBER(10)  NOT NULL REFERENCES APP_USER(user_id),
    dispensed_at     TIMESTAMP   NOT NULL
);

CREATE TABLE DISPENSING_ITEM (
    prescription_id  NUMBER(10)    NOT NULL REFERENCES DISPENSING(prescription_id),
    item_no          NUMBER(3)     NOT NULL,
    medicine_id      NUMBER(10)    NOT NULL REFERENCES MEDICINE(medicine_id),
    quantity         NUMBER(6)     NOT NULL CHECK (quantity > 0),
    unit_price       NUMBER(8)     NOT NULL,
    PRIMARY KEY (prescription_id, item_no)
);

CREATE TABLE SPECIALTY_FEE (
    specialty_id  NUMBER(10)  PRIMARY KEY REFERENCES SPECIALTY(specialty_id),
    fee           NUMBER(8)   NOT NULL CHECK (fee >= 0)
);

CREATE TABLE INVOICE (
    invoice_id        NUMBER(10)   PRIMARY KEY,
    invoice_no        VARCHAR2(20) NOT NULL UNIQUE,
    appointment_id    NUMBER(10)   NOT NULL UNIQUE REFERENCES APPOINTMENT(appointment_id),
    created_at        TIMESTAMP    NOT NULL,
    discount_percent  NUMBER(3)    DEFAULT 0 NOT NULL CHECK (discount_percent BETWEEN 0 AND 100),
    is_cancelled      NUMBER(1)    DEFAULT 0 NOT NULL,
    created_by        NUMBER(10)   NOT NULL REFERENCES APP_USER(user_id)
);

CREATE TABLE INVOICE_LINE (
    invoice_id   NUMBER(10)    NOT NULL REFERENCES INVOICE(invoice_id),
    line_no      NUMBER(3)     NOT NULL,
    description  VARCHAR2(150) NOT NULL,
    quantity     NUMBER(6)     NOT NULL CHECK (quantity > 0),
    unit_price   NUMBER(8)     NOT NULL CHECK (unit_price >= 0),
    PRIMARY KEY (invoice_id, line_no)
);

CREATE TABLE PAYMENT (
    payment_id   NUMBER(10)   PRIMARY KEY,
    invoice_id   NUMBER(10)   NOT NULL REFERENCES INVOICE(invoice_id),
    amount       NUMBER(9)    NOT NULL CHECK (amount > 0),
    method       VARCHAR2(20) NOT NULL CHECK (method IN ('CASH','CARD','MOBILE_WALLET')),
    paid_at      TIMESTAMP    NOT NULL,
    received_by  NUMBER(10)   NOT NULL REFERENCES APP_USER(user_id)
);

CREATE TABLE AUDIT_LOG (
    log_id     NUMBER(10)    PRIMARY KEY,
    logged_at  TIMESTAMP     NOT NULL,
    user_id    NUMBER(10)    REFERENCES APP_USER(user_id),
    username   VARCHAR2(50),
    action     VARCHAR2(40)  NOT NULL,
    details    VARCHAR2(300)
);
