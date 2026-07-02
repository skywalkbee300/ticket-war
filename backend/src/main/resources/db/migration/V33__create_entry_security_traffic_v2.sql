create table traffic_block_rules (
    id bigserial primary key,
    target_type varchar(20) not null,
    target_value varchar(120) not null,
    reason varchar(255) not null,
    risk_score integer not null default 0,
    active boolean not null default true,
    expires_at timestamptz,
    created_by bigint,
    created_at timestamptz not null,
    released_by bigint,
    released_at timestamptz,
    release_reason varchar(255)
);

create index idx_traffic_block_rules_active_target
    on traffic_block_rules (target_type, target_value, active, expires_at);

create index idx_traffic_block_rules_created_at
    on traffic_block_rules (created_at desc, id desc);

create table ticket_check_in_events (
    id bigserial primary key,
    ticket_number varchar(80),
    game_id bigint,
    seat_id bigint,
    gate varchar(80),
    admin_id bigint,
    result varchar(20) not null,
    failure_code varchar(80),
    message varchar(255),
    checked_at timestamptz not null
);

create index idx_ticket_check_in_events_checked_at
    on ticket_check_in_events (checked_at desc, id desc);

create index idx_ticket_check_in_events_gate_checked_at
    on ticket_check_in_events (gate, checked_at desc);

create index idx_ticket_check_in_events_admin_checked_at
    on ticket_check_in_events (admin_id, checked_at desc);
