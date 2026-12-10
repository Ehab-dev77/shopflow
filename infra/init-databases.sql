-- One PostgreSQL instance, one database per service: each service owns its schema and no
-- service can read another's tables. In production these would be separate instances.
CREATE DATABASE auth_db;
CREATE DATABASE product_db;
CREATE DATABASE order_db;
CREATE DATABASE notification_db;
