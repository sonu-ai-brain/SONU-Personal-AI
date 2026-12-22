-- SONU Facebook Page Engagement & Analytics
-- Run in Supabase SQL Editor

create table if not exists public.sonu_facebook_posts (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null,
  post_id text not null,
  post_message text default '',
  post_created_at timestamptz,
  permalink_url text default '',
  views bigint default 0,
  likes bigint default 0,
  comments_count bigint default 0,
  shares bigint default 0,
  engagement_score numeric default 0,
  topic text default '',
  analyzed_at timestamptz default now(),
  created_at timestamptz not null default now()
);

create unique index if not exists sonu_facebook_posts_unique on public.sonu_facebook_posts (owner_id, post_id);
create index if not exists sonu_facebook_posts_owner_idx on public.sonu_facebook_posts (owner_id, created_at desc);

create table if not exists public.sonu_facebook_comments (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null,
  post_id text not null,
  comment_id text not null,
  commenter_name text default '',
  comment_message text default '',
  comment_created_at timestamptz,
  replied boolean default false,
  reply_message text default '',
  replied_at timestamptz,
  sentiment text default '',  -- positive, neutral, negative
  created_at timestamptz not null default now()
);

create unique index if not exists sonu_facebook_comments_unique on public.sonu_facebook_comments (owner_id, comment_id);
create index if not exists sonu_facebook_comments_post_idx on public.sonu_facebook_comments (owner_id, post_id);

alter table public.sonu_facebook_posts enable row level security;
alter table public.sonu_facebook_comments enable row level security;

revoke all on public.sonu_facebook_posts from anon, authenticated;
revoke all on public.sonu_facebook_comments from anon, authenticated;

grant all on public.sonu_facebook_posts to service_role;
grant all on public.sonu_facebook_comments to service_role;
