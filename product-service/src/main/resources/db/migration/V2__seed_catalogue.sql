-- A small catalogue so the stack is usable immediately after `docker compose up`.

INSERT INTO products (sku, name, description, price, currency, stock_quantity, category) VALUES
    ('LAPTOP-DELL-5420', 'Dell Latitude 5420',
     '14-inch business laptop, Intel i5, 16GB RAM, 512GB SSD.', 32500.00, 'EGP', 12, 'laptops'),
    ('LAPTOP-HP-840',    'HP EliteBook 840 G8',
     '14-inch business laptop, Intel i7, 16GB RAM, 1TB SSD.', 41000.00, 'EGP', 7, 'laptops'),
    ('PHONE-SAMS-A54',   'Samsung Galaxy A54',
     '6.4-inch AMOLED, 128GB storage, 5000mAh battery.', 13750.00, 'EGP', 30, 'phones'),
    ('PHONE-XIAO-13',    'Xiaomi Redmi Note 13',
     '6.67-inch AMOLED, 256GB storage, 108MP camera.', 9400.00, 'EGP', 45, 'phones'),
    ('HEADSET-SONY-CH',  'Sony WH-CH720N',
     'Over-ear wireless headphones with active noise cancelling.', 5200.00, 'EGP', 25, 'audio'),
    ('MOUSE-LOGI-MX3',   'Logitech MX Master 3S',
     'Ergonomic wireless mouse, 8000 DPI, multi-device.', 4850.00, 'EGP', 18, 'accessories'),
    ('KEYB-KEYCH-K8',    'Keychron K8 Pro',
     'Tenkeyless mechanical keyboard, hot-swappable, Bluetooth.', 6300.00, 'EGP', 10, 'accessories'),
    ('MONITOR-LG-27',    'LG 27UP650',
     '27-inch 4K IPS monitor, USB-C, 60Hz.', 18900.00, 'EGP', 5, 'monitors'),
    ('SSD-SAMS-990',     'Samsung 990 EVO 1TB',
     'NVMe M.2 internal SSD, read up to 5000 MB/s.', 3950.00, 'EGP', 40, 'storage'),
    ('CHAIR-ERGO-01',    'ErgoFlow Mesh Chair',
     'Adjustable ergonomic office chair with lumbar support.', 7800.00, 'EGP', 0, 'furniture')
ON CONFLICT (sku) DO NOTHING;
