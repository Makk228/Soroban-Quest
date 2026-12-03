create schema if not exists delivery;
create table delivery.outbox (
    id uuid primary key,
    aggregate_id varchar(64) not null,
    payload text not null,
    created_at timestamptz not null default now()
);
create table delivery.inbox (
    event_id uuid primary key,
    processed_at timestamptz not null default now()
);
