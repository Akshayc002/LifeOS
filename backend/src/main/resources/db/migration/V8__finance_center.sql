-- Phase 3: Finance Center (Accounts, Categories, Transactions, Splits, Budgets, Recurring, Liabilities, Investments)

CREATE TABLE fin_accounts (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(120) NOT NULL,
    account_type VARCHAR(32) NOT NULL,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    opening_balance NUMERIC(18, 2) NOT NULL DEFAULT 0.00,
    institution_name VARCHAR(120),
    archived BOOLEAN NOT NULL DEFAULT FALSE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fin_accounts_owner ON fin_accounts(owner_user_id, archived, name);

CREATE TABLE fin_categories (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(80) NOT NULL,
    kind VARCHAR(16) NOT NULL,
    color VARCHAR(24),
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_fin_categories_owner_name_kind UNIQUE (owner_user_id, name, kind)
);

CREATE TABLE fin_transactions (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES fin_accounts(id) ON DELETE CASCADE,
    transfer_account_id UUID REFERENCES fin_accounts(id) ON DELETE SET NULL,
    category_id UUID REFERENCES fin_categories(id) ON DELETE SET NULL,
    direction VARCHAR(16) NOT NULL,
    amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    txn_date DATE NOT NULL,
    merchant VARCHAR(160),
    notes TEXT,
    source_type VARCHAR(24) NOT NULL DEFAULT 'MANUAL',
    import_batch_id UUID,
    import_row_hash VARCHAR(64),
    raw_import_row JSONB NOT NULL DEFAULT '{}'::jsonb,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX idx_fin_transactions_owner_date ON fin_transactions(owner_user_id, txn_date DESC, created_at DESC);
CREATE INDEX idx_fin_transactions_owner_account ON fin_transactions(owner_user_id, account_id, txn_date DESC);
CREATE INDEX idx_fin_transactions_owner_hash ON fin_transactions(owner_user_id, import_row_hash) WHERE import_row_hash IS NOT NULL;
CREATE INDEX idx_fin_transactions_fts
    ON fin_transactions
    USING GIN (to_tsvector('english', coalesce(merchant, '') || ' ' || coalesce(notes, '')));

CREATE TABLE fin_transaction_splits (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    transaction_id UUID NOT NULL REFERENCES fin_transactions(id) ON DELETE CASCADE,
    category_id UUID REFERENCES fin_categories(id) ON DELETE SET NULL,
    amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    notes VARCHAR(250)
);

CREATE INDEX idx_fin_splits_txn ON fin_transaction_splits(transaction_id);

CREATE TABLE fin_budgets (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    category_id UUID NOT NULL REFERENCES fin_categories(id) ON DELETE CASCADE,
    year_month VARCHAR(7) NOT NULL,
    limit_amount NUMERIC(18, 2) NOT NULL CHECK (limit_amount > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CONSTRAINT uq_fin_budgets_owner_cat_month UNIQUE (owner_user_id, category_id, year_month)
);

CREATE TABLE fin_recurring_rules (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    account_id UUID NOT NULL REFERENCES fin_accounts(id) ON DELETE CASCADE,
    category_id UUID REFERENCES fin_categories(id) ON DELETE SET NULL,
    direction VARCHAR(16) NOT NULL,
    amount NUMERIC(18, 2) NOT NULL CHECK (amount > 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    merchant VARCHAR(160),
    notes TEXT,
    frequency VARCHAR(16) NOT NULL,
    next_run_date DATE NOT NULL,
    active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE fin_liabilities (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    lender VARCHAR(120),
    principal_amount NUMERIC(18, 2) NOT NULL CHECK (principal_amount >= 0),
    outstanding_balance NUMERIC(18, 2) NOT NULL CHECK (outstanding_balance >= 0),
    interest_rate NUMERIC(6, 3) NOT NULL DEFAULT 0.000,
    emi_amount NUMERIC(18, 2) NOT NULL DEFAULT 0.00,
    due_day INT,
    tenure_months INT,
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE fin_investments (
    id UUID PRIMARY KEY,
    owner_user_id UUID NOT NULL REFERENCES users(id) ON DELETE CASCADE,
    name VARCHAR(160) NOT NULL,
    investment_type VARCHAR(24) NOT NULL,
    invested_amount NUMERIC(18, 2) NOT NULL CHECK (invested_amount >= 0),
    current_value NUMERIC(18, 2) NOT NULL CHECK (current_value >= 0),
    currency VARCHAR(3) NOT NULL DEFAULT 'INR',
    institution VARCHAR(120),
    maturity_date DATE,
    value_as_of_date DATE NOT NULL,
    value_source VARCHAR(120) NOT NULL DEFAULT 'Manual entry',
    notes TEXT,
    created_at TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT NOW()
);
