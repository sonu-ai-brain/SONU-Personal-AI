-- If a question contains a number, prefer chunks that explicitly contain it.
-- If no exact numeric match exists, fall back to relevant non-numeric context so
-- SONU can explain that the requested quantity is absent instead of returning
-- an empty result when useful surrounding information exists.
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
  with stopwords(word) as (
    select unnest(array[
      'কোন','কোনো','কোনটি','কোনগুলো','কী','কি','কেন','কিভাবে',
      'নথিতে','নথি','বই','অনুযায়ী','আমার','সংরক্ষিত','তথ্য',
      'বলা','হয়েছে','হয়','করতে','করা','উচিত','দাও','দেখাও',
      'বল','ব্যাখ্যা','করো','কীভাবে','কত','থাকে','আছে','হলো',
      'হবে','এর','ও','এবং','জন্য','আগে','পরে','মধ্যে','থেকে',
      'সঙ্গে','একটি','যে','তা','এই','সেই','সব','সম্পর্কে','কথা',
      'পরিবেশ','রক্ষার','রক্ষা','দরকার','জানাও','শুধু','প্রতিদিন',
      'হিসেবে','তাহলে','কিন্তু','যদি','কোথাও','pdf','ঘণ্টা',
      'ব্যবহার','উপায়','নিয়ে','নাম','পৃষ্ঠা','নম্বর',
      'the','a','an','is','are','was','were','what','which',
      'where','when','why','how','my','your','in','on','at','to',
      'for','of','and','or','from','about','tell','show','please'
    ]) as word
  ),
  query_tokens as (
    select lower(regexp_replace(token, '^[[:punct:]]+|[[:punct:]]+$', '', 'g')) as token
    from regexp_split_to_table(coalesce(query_text, ''), '\\s+') as token
  ),
  cleaned_query as (
    select string_agg(token, ' ' order by token) as query_text
    from query_tokens
    where token <> ''
      and token !~ '^[0-9০-৯]+$'
      and not exists (select 1 from stopwords where stopwords.word = query_tokens.token)
  ),
  numeric_query as (
    select coalesce(array_agg(token), array[]::text[]) as numbers
    from query_tokens
    where token ~ '^[0-9০-৯]+$'
  ),
  parsed_query as (
    select replace(
      plainto_tsquery('simple', coalesce(query_text, ''))::text,
      ' & ',
      ' | '
    )::tsquery as tsq
    from cleaned_query
  ),
  ranked as (
    select
      c.id as chunk_id,
      c.source_id,
      s.title as source_title,
      s.file_name,
      c.page_number,
      c.section_title,
      c.content,
      ts_rank_cd(c.search_vector, parsed_query.tsq) as keyword_rank,
      c.created_at,
      not exists (
        select 1
        from unnest(numeric_query.numbers) as required_number
        where position(required_number in c.content) = 0
      ) as numeric_match
    from public.sonu_knowledge_chunks c
    join public.sonu_knowledge_sources s on s.id = c.source_id
    cross join parsed_query
    cross join numeric_query
    where
      (filter_owner_id is null or c.owner_id = filter_owner_id)
      and s.status in ('completed', 'partial')
      and numnode(parsed_query.tsq) > 0
      and c.search_vector @@ parsed_query.tsq
  ),
  has_exact_numeric_match as (
    select exists (
      select 1 from ranked
      where cardinality((select numbers from numeric_query)) > 0
        and numeric_match
    ) as found
  ),
  eligible as (
    select ranked.*
    from ranked
    cross join has_exact_numeric_match
    cross join numeric_query
    where cardinality(numeric_query.numbers) = 0
       or not has_exact_numeric_match.found
       or ranked.numeric_match
  ),
  best_rank as (
    select max(keyword_rank) as top_rank from eligible
  )
  select
    eligible.chunk_id,
    eligible.source_id,
    eligible.source_title,
    eligible.file_name,
    eligible.page_number,
    eligible.section_title,
    eligible.content,
    eligible.keyword_rank
  from eligible
  cross join best_rank
  where eligible.keyword_rank >= best_rank.top_rank * 0.55
  order by eligible.keyword_rank desc, eligible.created_at desc
  limit least(greatest(coalesce(match_count, 8), 1), 20);
$function$;