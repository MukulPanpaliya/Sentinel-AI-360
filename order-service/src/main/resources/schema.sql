CREATE TABLE IF NOT EXISTS outbox (id uuid PRIMARY KEY,event_key text NOT NULL,payload text NOT NULL,created_at timestamptz NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS orders(id uuid PRIMARY KEY,sku text NOT NULL,quantity integer NOT NULL,status text NOT NULL,detail text,created_at timestamptz NOT NULL DEFAULT now());
