CREATE TABLE IF NOT EXISTS outbox (id uuid PRIMARY KEY,event_key text NOT NULL,payload text NOT NULL,created_at timestamptz NOT NULL DEFAULT now());
CREATE TABLE IF NOT EXISTS payments(order_id uuid PRIMARY KEY,amount_cents bigint NOT NULL,status text NOT NULL,created_at timestamptz DEFAULT now());
