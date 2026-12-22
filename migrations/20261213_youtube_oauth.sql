-- SONU YouTube OAuth and encrypted token storage
create table if not exists public.sonu_google_oauth_states (
  state_hash text primary key,
  owner_id text not null,
  expires_at timestamptz not null,
  created_at timestamptz not null default now()
);
create index if not exists sonu_google_oauth_states_expiry_idx on public.sonu_google_oauth_states (expires_at);
create table if not exists public.sonu_youtube_connections (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null unique,
  channel_id text not null,
  channel_title text not null default '',
  channel_custom_url text not null default '',
  access_token_ciphertext text not null,
  access_token_iv text not null,
  access_token_tag text not null,
  refresh_token_ciphertext text,
  refresh_token_iv text,
  refresh_token_tag text,
  token_expires_at timestamptz,
  granted_scopes text[] not null default '{}',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);
alter table public.sonu_google_oauth_states enable row level security;
alter table public.sonu_youtube_connections enable row level security;
revoke all on public.sonu_google_oauth_states from anon, authenticated;
revoke all on public.sonu_youtube_connections from anon, authenticated;
grant all on public.sonu_google_oauth_states to service_role;
grant all on public.sonu_youtube_connections to service_role;
