-- Keep the live Knowledge Base search fix reproducible in source control.
-- The live Supabase project already has this migration applied as
-- 20261214173012 / fix_knowledge_search_or_terms.
create or replace function public.sonu_search_knowledge(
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
  keyword_rank real
)
language sql
stable
set search_path to ''
as $function$
  with parsed_query as (
    select replace(
      plainto_tsquery('simple', coalesce(query_text, ''))::text,
      ' & ',
      ' | '
    )::tsquery as tsq
  )
  select
    c.id,
    c.source_id,
    s.title,
    s.file_name,
    c.page_number,
    c.section_title,
    c.content,
    ts_rank_cd(c.search_vector, parsed_query.tsq) as keyword_rank
  from public.sonu_knowledge_chunks c
  join public.sonu_knowledge_sources s on s.id = c.source_id
  cross join parsed_query
  where
    (filter_owner_id is null or c.owner_id = filter_owner_id)
    and s.status in ('completed', 'partial')
    and numnode(parsed_query.tsq) > 0
    and c.search_vector @@ parsed_query.tsq
  order by keyword_rank desc, c.created_at desc
  limit least(greatest(coalesce(match_count, 8), 1), 20);
$function$;
