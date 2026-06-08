insert into products (sku, name, stock, created_at, updated_at)
values
    ('LAPTOP-PRO-14', 'Laptop Pro 14', 12, now(), now()),
    ('WIRELESS-MOUSE', 'Wireless Mouse', 50, now(), now()),
    ('USB-C-DOCK', 'USB-C Dock', 20, now(), now())
on conflict (sku) do nothing;
