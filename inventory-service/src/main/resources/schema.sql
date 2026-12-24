CREATE TABLE IF NOT EXISTS outbox (id uuid PRIMARY KEY,event_key text NOT NULL,payload text NOT NULL,created_at timestamptz NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS stock (sku text PRIMARY KEY,quantity integer NOT NULL CHECK(quantity>=0));
INSERT INTO stock(sku,quantity) VALUES ('LAPTOP',30),('HEADPHONES',100),('KEYBOARD',50) ON CONFLICT DO NOTHING;
CREATE TABLE IF NOT EXISTS reservations(order_id uuid PRIMARY KEY,sku text NOT NULL,quantity integer NOT NULL,status text NOT NULL);
