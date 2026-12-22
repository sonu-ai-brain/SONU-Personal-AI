-- SONU Knowledge Base: stored documents and searchable chunks
-- Run in Supabase SQL Editor (Dashboard → SQL Editor → paste → Run)

-- ============================================================
-- Table 1: sonu_documents — one row per uploaded file
-- ============================================================
create table if not exists public.sonu_documents (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null,
  title text not null,
  file_type text not null default 'txt',
  content text not null default '',
  char_count integer not null default 0,
  chunk_count integer not null default 0,
  source_note text not null default '',
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now()
);

create index if not exists sonu_documents_owner_idx on public.sonu_documents (owner_id, created_at desc);

-- ============================================================
-- Table 2: sonu_document_chunks — small searchable pieces
-- Each chunk keeps its position so answers can cite sections
-- ============================================================
create table if not exists public.sonu_document_chunks (
  id uuid primary key default gen_random_uuid(),
  document_id uuid not null references public.sonu_documents(id) on delete cascade,
  owner_id text not null,
  chunk_index integer not null,
  content text not null,
  char_count integer not null default 0,
  created_at timestamptz not null default now()
);

create index if not exists sonu_document_chunks_doc_idx on public.sonu_document_chunks (document_id, chunk_index);
create index if not exists sonu_document_chunks_owner_idx on public.sonu_document_chunks (owner_id);

-- ============================================================
-- Row Level Security: only the backend service role may touch
-- these tables (same policy pattern as existing SONU tables)
-- ============================================================
alter table public.sonu_documents enable row level security;
alter table public.sonu_document_chunks enable row level security;

revoke all on public.sonu_documents from anon, authenticated;
revoke all on public.sonu_document_chunks from anon, authenticated;

grant all on public.sonu_documents to service_role;
grant all on public.sonu_document_chunks to service_role;
