-- Additive SONU Knowledge Base schema. Existing memory/task tables are untouched.
create table if not exists public.sonu_knowledge_sources (
 id uuid primary key default gen_random_uuid(), owner_id text not null,
 source_type text not null check (source_type in ('file','text','url','folder_file')),
 title text not null, file_name text, mime_type text, source_url text, storage_path text, checksum text,
 status text not null default 'pending' check (status in ('pending','processing','completed','partial','failed')),
 total_pages integer not null default 0 check (total_pages >= 0),
 extracted_chars integer not null default 0 check (extracted_chars >= 0),
 chunk_count integer not null default 0 check (chunk_count >= 0),
 error_summary text, metadata jsonb not null default '{}'::jsonb,
 created_at timestamptz not null default now(), processed_at timestamptz
);
create unique index if not exists sonu_knowledge_sources_owner_checksum_uidx on public.sonu_knowledge_sources(owner_id, checksum) where checksum is not null;
create index if not exists sonu_knowledge_sources_owner_created_idx on public.sonu_knowledge_sources(owner_id, created_at desc);
create index if not exists sonu_knowledge_sources_owner_status_idx on public.sonu_knowledge_sources(owner_id, status);
create table if not exists public.sonu_knowledge_chunks (
 id uuid primary key default gen_random_uuid(), owner_id text not null,
 source_id uuid not null references public.sonu_knowledge_sources(id) on delete cascade,
 chunk_index integer not null check (chunk_index >= 0),
 content text not null check (char_length(btrim(content)) > 0),
 page_number integer check (page_number is null or page_number > 0),
 section_title text, token_estimate integer not null default 0 check (token_estimate >= 0),
 search_vector tsvector generated always as (to_tsvector('simple', coalesce(content,''))) stored,
 created_at timestamptz not null default now(), unique(source_id, chunk_index)
);
create index if not exists sonu_knowledge_chunks_owner_source_idx on public.sonu_knowledge_chunks(owner_id, source_id);
create index if not exists sonu_knowledge_chunks_search_idx on public.sonu_knowledge_chunks using gin(search_vector);
alter table public.sonu_knowledge_sources enable row level security;
alter table public.sonu_knowledge_chunks enable row level security;
revoke all on public.sonu_knowledge_sources from anon, authenticated;
revoke all on public.sonu_knowledge_chunks from anon, authenticated;
grant all on public.sonu_knowledge_sources to service_role;
grant all on public.sonu_knowledge_chunks to service_role;
create or replace function public.sonu_search_knowledge(query_text text, match_count integer default 8, filter_owner_id text default null)
returns table (chunk_id uuid, source_id uuid, source_title text, file_name text, page_number integer, section_title text, content text, keyword_rank real)
language sql stable security invoker set search_path = ''
as $$
 select c.id, c.source_id, s.title, s.file_name, c.page_number, c.section_title, c.content,
  ts_rank_cd(c.search_vector, plainto_tsquery('simple', coalesce(query_text,''))) as keyword_rank
 from public.sonu_knowledge_chunks c join public.sonu_knowledge_sources s on s.id=c.source_id
 where (filter_owner_id is null or c.owner_id=filter_owner_id) and s.status in ('completed','partial')
  and nullif(btrim(query_text),'') is not null and c.search_vector @@ plainto_tsquery('simple',query_text)
 order by keyword_rank desc, c.created_at desc limit least(greatest(coalesce(match_count,8),1),20);
$$;
revoke all on function public.sonu_search_knowledge(text,integer,text) from public, anon, authenticated;
grant execute on function public.sonu_search_knowledge(text,integer,text) to service_role;
insert into storage.buckets (id,name,public,file_size_limit,allowed_mime_types)
values ('sonu-knowledge-originals','sonu-knowledge-originals',false,26214400,
 array['application/pdf','image/jpeg','image/png','text/plain','text/html','application/vnd.openxmlformats-officedocument.wordprocessingml.document','application/msword'])
on conflict (id) do nothing;