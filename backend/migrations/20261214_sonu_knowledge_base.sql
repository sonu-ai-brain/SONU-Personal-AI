-- Additive SONU Knowledge Base schema. Existing memory/task tables are untouched.
create schema if not exists extensions;
create extension if not exists vector with schema extensions;

create table if not exists public.sonu_knowledge_sources (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null,
  source_type text not null check (source_type in ('file','text','url','folder_file')),
  title text not null,
  file_name text,
  mime_type text,
  source_url text,
  storage_path text,
  checksum text,
  status text not null default 'pending'
    check (status in ('pending','processing','completed','partial','failed')),
  total_pages integer not null default 0 check (total_pages >= 0),
  extracted_chars integer not null default 0 check (extracted_chars >= 0),
  chunk_count integer not null default 0 check (chunk_count >= 0),
  error_summary text,
  metadata jsonb not null default '{}'::jsonb,
  created_at timestamptz not null default now(),
  processed_at timestamptz
);

create unique index if not exists sonu_knowledge_sources_owner_checksum_uidx
  on public.sonu_knowledge_sources(owner_id, checksum)
  where checksum is not null;
create index if not exists sonu_knowledge_sources_owner_created_idx
  on public.sonu_knowledge_sources(owner_id, created_at desc);
create index if not exists sonu_knowledge_sources_owner_status_idx
  on public.sonu_knowledge_sources(owner_id, status);

create table if not exists public.sonu_knowledge_chunks (
  id uuid primary key default gen_random_uuid(),
  owner_id text not null,
  source_id uuid not null references public.sonu_knowledge_sources(id) on delete cascade,
  chunk_index integer not null check (chunk_index >= 0),
  content text not null check (char_length(btrim(content)) > 0),
  page_number integer check (page_number is null or page_number > 0),
  section_title text,
  token_estimate integer not null default 0 check (token_estimate >= 0),
  embedding extensions.vector(768),
  search_vector tsvector generated always as (to_tsvector('simple', coalesce(content,''))) stored,
  created_at timestamptz not null default now(),
  unique(source_id, chunk_index)
);
create index if not exists sonu_knowledge_chunks_owner_source_idx
  on public.sonu_knowledge_chunks(owner_id, source_id);
create index if not exists sonu_knowledge_chunks_search_idx
  on public.sonu_knowledge_chunks using gin(search_vector);
create index if not exists sonu_knowledge_chunks_embedding_idx
  on public.sonu_knowledge_chunks using hnsw(embedding vector_cosine_ops)
  where embedding is not null;

alter table public.sonu_knowledge_sources enable row level security;
alter table public.sonu_knowledge_chunks enable row level security;
revoke all on public.sonu_knowledge_sources from anon, authenticated;
revoke all on public.sonu_knowledge_chunks from anon, authenticated;
grant all on public.sonu_knowledge_sources to service_role;
grant all on public.sonu_knowledge_chunks to service_role;

create or replace function public.sonu_search_knowledge(
  query_embedding extensions.vector(768),
  query_text text,
  match_count integer default 8,
  filter_owner_id text default null
)
returns table (
  chunk_id uuid,
  source_id uuid,
  source_title text,
  file_name text,
  page_number integer,
  section_title text,
  content text,
  similarity double precision,
  keyword_rank real
)
language sql
stable
security invoker
set search_path = ''
as $$
  with candidates as (
    select c.id, c.source_id, c.page_number, c.section_title, c.content,
      case when query_embedding is null or c.embedding is null then 0::double precision
           else 1 - (c.embedding <=> query_embedding) end as similarity,
      case when nullif(btrim(query_text), '') is null then 0::real
           else ts_rank_cd(c.search_vector, plainto_tsquery('simple', query_text)) end as keyword_rank
    from public.sonu_knowledge_chunks c
    where (filter_owner_id is null or c.owner_id = filter_owner_id)
      and (
        (query_embedding is not null and c.embedding is not null)
        or (nullif(btrim(query_text), '') is not null and c.search_vector @@ plainto_tsquery('simple', query_text))
      )
  )
  select x.id, x.source_id, s.title, s.file_name, x.page_number,
    x.section_title, x.content, x.similarity, x.keyword_rank
  from candidates x
  join public.sonu_knowledge_sources s on s.id = x.source_id
  where s.status in ('completed','partial')
  order by (x.similarity * 0.7 + least(x.keyword_rank::double precision, 1) * 0.3) desc,
    x.keyword_rank desc
  limit least(greatest(coalesce(match_count, 8), 1), 20);
$$;

revoke all on function public.sonu_search_knowledge(extensions.vector, text, integer, text) from public, anon, authenticated;
grant execute on function public.sonu_search_knowledge(extensions.vector, text, integer, text) to service_role;

insert into storage.buckets (id, name, public, file_size_limit, allowed_mime_types)
values ('sonu-knowledge-originals', 'sonu-knowledge-originals', false, 26214400,
  array['application/pdf','image/jpeg','image/png','text/plain','text/html','application/vnd.openxmlformats-officedocument.wordprocessingml.document','application/msword'])
on conflict (id) do nothing;
