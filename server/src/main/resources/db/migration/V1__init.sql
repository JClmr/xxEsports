create table users (
    id uuid primary key,
    email varchar(254) not null unique,
    nickname varchar(64) not null,
    avatar_file_id uuid,
    status varchar(20) not null default 'ACTIVE',
    age_confirmed boolean not null default false,
    personalized boolean not null default true,
    marketing boolean not null default false,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table staff_members (
    user_id uuid primary key references users(id) on delete cascade,
    role varchar(20) not null,
    display_name varchar(64) not null,
    bio varchar(500) not null default '',
    tags varchar(255) not null default '',
    online boolean not null default false,
    rating numeric(3,2) not null default 5.00,
    completed_count integer not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table staff_invites (
    code varchar(16) primary key,
    role varchar(20) not null,
    created_by uuid references users(id),
    expires_at timestamptz not null,
    used_by uuid,
    used_at timestamptz,
    created_at timestamptz not null default now()
);

create table refresh_tokens (
    id uuid primary key,
    user_id uuid not null references users(id) on delete cascade,
    token_hash varchar(128) not null unique,
    expires_at timestamptz not null,
    revoked_at timestamptz,
    created_at timestamptz not null default now()
);

create table company_profile (
    id varchar(40) primary key,
    name varchar(80) not null,
    tagline varchar(160),
    description text,
    logo_file_id uuid,
    hours varchar(80),
    service_phone varchar(40),
    updated_at timestamptz not null default now()
);

create table games (
    id varchar(40) primary key,
    name varchar(40) not null,
    short_name varchar(10) not null,
    accent varchar(16) not null,
    sort_order integer not null default 0
);

create table products (
    id uuid primary key,
    game_id varchar(40) not null references games(id),
    category varchar(40) not null,
    type varchar(30) not null,
    title varchar(80) not null,
    subtitle varchar(160) not null default '',
    description text not null default '',
    cover_file_id uuid,
    price_cents integer not null,
    original_price_cents integer,
    duration_minutes integer,
    stock integer not null default 99,
    unlimited_stock boolean not null default false,
    tags varchar(255) not null default '',
    target_amount bigint,
    delivery_hours integer,
    completion_criteria text,
    compensation_rule text,
    status varchar(20) not null default 'ACTIVE',
    review_status varchar(20) not null default 'APPROVED',
    sales_count integer not null default 0,
    rating numeric(3,2) not null default 5.00,
    rating_count integer not null default 0,
    sort_weight integer not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table product_skus (
    id uuid primary key,
    product_id uuid not null references products(id) on delete cascade,
    name varchar(80) not null,
    price_cents integer not null,
    original_price_cents integer,
    stock integer not null default 99,
    unlimited_stock boolean not null default false,
    duration_minutes integer,
    enabled boolean not null default true,
    sort_order integer not null default 0
);

create table product_media (
    id uuid primary key,
    product_id uuid not null references products(id) on delete cascade,
    file_id uuid not null,
    sort_order integer not null default 0
);

create table files (
    id uuid primary key,
    owner_user_id uuid,
    original_name varchar(255),
    mime varchar(80) not null,
    size_bytes bigint not null,
    storage_path varchar(400) not null,
    kind varchar(40) not null,
    created_at timestamptz not null default now()
);

create table announcements (
    id uuid primary key,
    title varchar(120) not null,
    body text not null,
    pinned boolean not null default false,
    status varchar(20) not null default 'PUBLISHED',
    published_at timestamptz not null default now(),
    updated_at timestamptz not null default now()
);

create table coupons (
    id uuid primary key,
    title varchar(80) not null,
    description varchar(160) not null default '',
    amount_cents integer not null,
    min_spend_cents integer not null default 0,
    expires_at timestamptz,
    active boolean not null default true
);

create table orders (
    id uuid primary key,
    order_no varchar(32) not null unique,
    user_id uuid not null references users(id),
    product_id uuid references products(id),
    sku_id uuid references product_skus(id),
    title_snapshot varchar(120) not null,
    sku_name_snapshot varchar(80) not null,
    cover_file_id uuid,
    unit_price_cents integer not null,
    quantity integer not null default 1,
    total_cents integer not null,
    discount_cents integer not null default 0,
    payable_cents integer not null,
    status varchar(32) not null,
    pay_method varchar(20),
    game_account varchar(100) not null default '',
    server_name varchar(80) not null default '',
    note varchar(300) not null default '',
    scheduled_at timestamptz,
    player_user_id uuid references users(id),
    assignee_name varchar(64),
    proof_note text,
    reject_reason text,
    refund_reason text,
    dispute_reason text,
    player_share_bps integer not null default 6000,
    player_share_cents integer not null default 0,
    created_at timestamptz not null default now(),
    updated_at timestamptz not null default now(),
    paid_at timestamptz,
    accepted_at timestamptz,
    started_at timestamptz,
    submitted_at timestamptz,
    completed_at timestamptz,
    cancelled_at timestamptz,
    expires_at timestamptz,
    version integer not null default 0
);

create table order_status_logs (
    id uuid primary key,
    order_id uuid not null references orders(id) on delete cascade,
    status varchar(32) not null,
    title varchar(80) not null,
    detail varchar(300) not null default '',
    actor_role varchar(20) not null,
    created_at timestamptz not null default now()
);

create table order_evidence (
    id uuid primary key,
    order_id uuid not null references orders(id) on delete cascade,
    file_id uuid not null references files(id),
    kind varchar(20) not null default 'COMPLETION',
    note varchar(300) not null default '',
    uploaded_by uuid not null,
    created_at timestamptz not null default now()
);

create table order_offers (
    order_id uuid not null references orders(id) on delete cascade,
    player_user_id uuid not null references users(id) on delete cascade,
    status varchar(20) not null default 'OFFERED',
    created_at timestamptz not null default now(),
    responded_at timestamptz,
    primary key (order_id, player_user_id)
);

create table chat_messages (
    id uuid primary key,
    order_id uuid not null references orders(id) on delete cascade,
    sender_user_id uuid not null references users(id),
    sender_role varchar(20) not null,
    content varchar(1000) not null default '',
    file_id uuid,
    created_at timestamptz not null default now()
);

create table chat_reads (
    order_id uuid not null references orders(id) on delete cascade,
    user_id uuid not null references users(id) on delete cascade,
    last_read_at timestamptz not null default now(),
    primary key (order_id, user_id)
);

create table reviews (
    id uuid primary key,
    order_id uuid not null unique references orders(id) on delete cascade,
    user_id uuid not null references users(id),
    rating integer not null check (rating between 1 and 5),
    content varchar(500) not null default '',
    anonymous boolean not null default false,
    created_at timestamptz not null default now()
);

create table favorites (
    user_id uuid not null references users(id) on delete cascade,
    product_id uuid not null references products(id) on delete cascade,
    created_at timestamptz not null default now(),
    primary key (user_id, product_id)
);

create table wallet_accounts (
    user_id uuid primary key references users(id) on delete cascade,
    available_cents bigint not null default 0,
    pending_cents bigint not null default 0,
    updated_at timestamptz not null default now()
);

create table ledger_entries (
    id bigserial primary key,
    user_id uuid not null references users(id),
    order_id uuid,
    type varchar(30) not null,
    amount_cents bigint not null,
    balance_after bigint not null,
    memo varchar(160) not null default '',
    created_at timestamptz not null default now()
);

create table withdrawals (
    id uuid primary key,
    user_id uuid not null references users(id),
    amount_cents bigint not null,
    account_label varchar(80) not null default '',
    status varchar(20) not null default 'PENDING_REVIEW',
    created_at timestamptz not null default now(),
    processed_at timestamptz
);

create table notifications (
    id uuid primary key,
    user_id uuid not null references users(id) on delete cascade,
    title varchar(80) not null,
    body varchar(300) not null,
    type varchar(30) not null default 'ORDER',
    order_id uuid,
    read boolean not null default false,
    created_at timestamptz not null default now()
);

create table audit_logs (
    id bigserial primary key,
    actor_user_id uuid,
    action varchar(80) not null,
    resource_type varchar(40) not null,
    resource_id varchar(80),
    detail varchar(500) not null default '',
    created_at timestamptz not null default now()
);

create index idx_products_game_status on products(game_id, status, sort_weight desc);
create index idx_products_created on products(created_at desc);
create index idx_orders_user_created on orders(user_id, created_at desc);
create index idx_orders_status_created on orders(status, created_at desc);
create index idx_orders_player on orders(player_user_id, status);
create index idx_order_logs_order on order_status_logs(order_id, created_at);
create index idx_order_evidence_order on order_evidence(order_id, created_at);
create index idx_chat_order on chat_messages(order_id, created_at);
create index idx_notifications_user on notifications(user_id, read, created_at desc);
create index idx_ledger_user on ledger_entries(user_id, created_at desc);
create index idx_staff_invites_expires on staff_invites(expires_at);
