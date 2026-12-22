-- SONU WhatsApp Messaging & Auto-Reply System
-- Run in Supabase SQL Editor (Dashboard → SQL Editor → paste → Run)

-- ============================================================
-- Table 1: sonu_whatsapp_messages — incoming/outgoing messages
-- ============================================================
create table if not exists public.sonu_whatsapp_messages (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null,
  message_id text,               -- WhatsApp message id (optional)
  contact_number text not null,  -- phone number
  contact_name text default '',  -- contact name if available
  message_type text not null default 'text', -- text, media, etc.
  direction text not null,        -- 'incoming' | 'outgoing'
  content text not null default '',
  status text not null default 'pending', -- pending, sent, delivered, read, failed
  replied_at timestamptz,        -- when SONU replied (if auto-replied)
  created_at timestamptz not null default now()
);

create index if not exists sonu_whatsapp_messages_owner_idx on public.sonu_whatsapp_messages (owner_id, created_at desc);
create index if not exists sonu_whatsapp_messages_number_idx on public.sonu_whatsapp_messages (owner_id, contact_number);

-- ============================================================
-- Table 2: sonu_whatsapp_settings — auto-reply settings per owner
-- ============================================================
create table if not exists public.sonu_whatsapp_settings (
  id uuid primary key default gen_random_uuid(),
  owner_id text unique not null,
  auto_reply_enabled boolean not null default false,
  auto_reply_text text default 'আমি এখন অনুপস্থিত।message পেয়েছি, শীঘ্রই উত্তর দিচ্ছি।',
  away_message text default 'আমি এখন অ.dartboard-এ নেই। পরে মেসেজ দেন।',
  updated_at timestamptz not null default now()
);

-- ============================================================
-- Row Level Security
-- ============================================================
alter table public.sonu_whatsapp_messages enable row level security;
alter table public.sonu_whatsapp_settings enable row level security;

revoke all on public.sonu_whatsapp_messages from anon, authenticated;
revoke all on public.sonu_whatsapp_settings from anon, authenticated;

grant all on public.sonu_whatsapp_messages to service_role;
grant all on public.sonu_whatsapp_settings to service_role;
