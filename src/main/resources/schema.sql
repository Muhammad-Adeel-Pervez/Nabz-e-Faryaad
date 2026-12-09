-- Nabz e Faryaad: database schema (Oracle). Each statement ends with a semicolon.

CREATE TABLE SPECIALTY (
    specialty_id   NUMBER(10)    PRIMARY KEY,
    specialty_name VARCHAR2(60)  NOT NULL UNIQUE
);

CREATE TABLE CLINIC (
    clinic_id    NUMBER(10)     PRIMARY KEY,
    clinic_name  VARCHAR2(100)  NOT NULL,
    address      VARCHAR2(200),
    open_time    VARCHAR2(5)    NOT NULL,
    close_time   VARCHAR2(5)    NOT NULL
);

CREATE TABLE APP_USER (
    user_id             NUMBER(10)    PRIMARY KEY,
    user_role           VARCHAR2(20)  NOT NULL
                        CHECK (user_role IN ('ADMIN','NURSE','RECEPTIONIST','DOCTOR','SUPPORT')),
    full_name           VARCHAR2(100) NOT NULL,
    username            VARCHAR2(40)  NOT NULL UNIQUE,
    pwd_hash            VARCHAR2(64)  NOT NULL,
    contact_no          VARCHAR2(20),
    is_active           NUMBER(1)     DEFAULT 1 NOT NULL,
    shift_name          VARCHAR2(30),
    desk_no             NUMBER(5),
    working_days        VARCHAR2(40),
    shift_start         VARCHAR2(5),
    shift_end           VARCHAR2(5),
    avg_consult_minutes NUMBER(4),
    specialty_id        NUMBER(10)    REFERENCES SPECIALTY(specialty_id),
    clinic_id           NUMBER(10)    REFERENCES CLINIC(clinic_id)
);

CREATE TABLE PATIENT (
    patient_id  NUMBER(10)    PRIMARY KEY,
    full_name   VARCHAR2(100) NOT NULL,
    age         NUMBER(3)     NOT NULL CHECK (age BETWEEN 0 AND 130),
    gender      VARCHAR2(10)  NOT NULL,
    phone       VARCHAR2(20)  NOT NULL,
    address     VARCHAR2(200)
);

CREATE TABLE APPOINTMENT (
    appointment_id  NUMBER(10)   PRIMARY KEY,
    appt_date       DATE         NOT NULL,
    scheduled_time  VARCHAR2(5)  NOT NULL,
    expected_time   VARCHAR2(5)  NOT NULL,
    appt_status     VARCHAR2(20) NOT NULL
                    CHECK (appt_status IN ('BOOKED','CHECKED_IN','IN_PROGRESS','COMPLETED','RESCHEDULED','CANCELLED')),
    is_walk_in      NUMBER(1)    DEFAULT 0 NOT NULL,
    patient_id      NUMBER(10)   NOT NULL REFERENCES PATIENT(patient_id),
    doctor_id       NUMBER(10)   NOT NULL REFERENCES APP_USER(user_id),
    booked_by       NUMBER(10)   NOT NULL REFERENCES APP_USER(user_id)
);

CREATE TABLE RESCHEDULE_RECORD (
    appointment_id  NUMBER(10)    NOT NULL REFERENCES APPOINTMENT(appointment_id),
    seq_no          NUMBER(5)     NOT NULL,
    old_time        VARCHAR2(5)   NOT NULL,
    new_time        VARCHAR2(5)   NOT NULL,
    changed_at      TIMESTAMP     NOT NULL,
    reason          VARCHAR2(200),
    PRIMARY KEY (appointment_id, seq_no)
);

CREATE TABLE QUEUE_ENTRY (
    queue_entry_id  NUMBER(10)    PRIMARY KEY,
    token_no        NUMBER(6)     NOT NULL,
    arrival_time    TIMESTAMP     NOT NULL,
    called_at       TIMESTAMP,
    priority_score  NUMBER(5)     DEFAULT 0 NOT NULL,
    queue_position  NUMBER(5)     DEFAULT 0 NOT NULL,
    queue_status    VARCHAR2(20)  NOT NULL
                    CHECK (queue_status IN ('WAITING','CALLED','IN_CONSULTATION','DONE')),
    appointment_id  NUMBER(10)    NOT NULL UNIQUE REFERENCES APPOINTMENT(appointment_id)
);

CREATE TABLE SYMPTOM (
    symptom_id    NUMBER(10)    PRIMARY KEY,
    symptom_name  VARCHAR2(80)  NOT NULL UNIQUE,
    points        NUMBER(4)     NOT NULL CHECK (points BETWEEN 0 AND 100)
);

CREATE TABLE TRIAGE_RULE (
    rule_id           NUMBER(10)   PRIMARY KEY,
    level_name        VARCHAR2(10) NOT NULL UNIQUE
                      CHECK (level_name IN ('CRITICAL','HIGH','MEDIUM','LOW')),
    min_score         NUMBER(5)    NOT NULL,
    max_score         NUMBER(5)    NOT NULL,
    max_wait_minutes  NUMBER(4)    NOT NULL
);

CREATE TABLE SYMPTOM_ASSESSMENT (
    assessment_id   NUMBER(10)    PRIMARY KEY,
    assessed_at     TIMESTAMP     NOT NULL,
    temperature     NUMBER(4,1),
    blood_pressure  VARCHAR2(10),
    pulse           NUMBER(3),
    priority_score  NUMBER(5)     DEFAULT 0 NOT NULL,
    priority_level  VARCHAR2(10),
    has_repeat      NUMBER(1)     DEFAULT 0 NOT NULL,
    note            VARCHAR2(400),
    queue_entry_id  NUMBER(10)    NOT NULL REFERENCES QUEUE_ENTRY(queue_entry_id),
    nurse_id        NUMBER(10)    NOT NULL REFERENCES APP_USER(user_id)
);

CREATE TABLE ASSESSMENT_SYMPTOM (
    assessment_id  NUMBER(10)  NOT NULL REFERENCES SYMPTOM_ASSESSMENT(assessment_id),
    symptom_id     NUMBER(10)  NOT NULL REFERENCES SYMPTOM(symptom_id),
    severity       NUMBER(1)   NOT NULL CHECK (severity BETWEEN 1 AND 5),
    PRIMARY KEY (assessment_id, symptom_id)
);

CREATE TABLE EMERGENCY_OVERRIDE (
    override_id      NUMBER(10)    PRIMARY KEY,
    reason           VARCHAR2(400) NOT NULL,
    override_time    TIMESTAMP     NOT NULL,
    queue_entry_id   NUMBER(10)    NOT NULL UNIQUE REFERENCES QUEUE_ENTRY(queue_entry_id),
    receptionist_id  NUMBER(10)    NOT NULL REFERENCES APP_USER(user_id)
);

CREATE TABLE CONSULTATION (
    consultation_id  NUMBER(10)     PRIMARY KEY,
    start_time       TIMESTAMP      NOT NULL,
    end_time         TIMESTAMP      NOT NULL,
    findings         VARCHAR2(1000),
    diagnosis        VARCHAR2(500)  NOT NULL,
    notes            VARCHAR2(1000),
    follow_up_date   DATE,
    appointment_id   NUMBER(10)     NOT NULL UNIQUE REFERENCES APPOINTMENT(appointment_id)
);

CREATE TABLE PRESCRIPTION (
    prescription_id  NUMBER(10)     PRIMARY KEY,
    issued_at        TIMESTAMP      NOT NULL,
    instructions     VARCHAR2(1000),
    consultation_id  NUMBER(10)     NOT NULL UNIQUE REFERENCES CONSULTATION(consultation_id)
);

CREATE TABLE PRESCRIPTION_ITEM (
    prescription_id  NUMBER(10)    NOT NULL REFERENCES PRESCRIPTION(prescription_id),
    item_no          NUMBER(3)     NOT NULL,
    medicine_name    VARCHAR2(100) NOT NULL,
    dose             VARCHAR2(50)  NOT NULL,
    times_per_day    NUMBER(2)     NOT NULL,
    days             NUMBER(3)     NOT NULL,
    PRIMARY KEY (prescription_id, item_no)
);

CREATE TABLE ANALYTICAL_REPORT (
    report_id     NUMBER(10)   PRIMARY KEY,
    report_type   VARCHAR2(40) NOT NULL,
    from_date     DATE         NOT NULL,
    to_date       DATE         NOT NULL,
    generated_at  TIMESTAMP    NOT NULL,
    admin_id      NUMBER(10)   NOT NULL REFERENCES APP_USER(user_id)
);
