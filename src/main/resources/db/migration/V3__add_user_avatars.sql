-- At most one avatar per user: the picture of the identity provider (OIDC "picture" claim), downloaded and stored.
create table user_avatars (
  username text primary key check (char_length(username) >= 1),
  -- No "on delete" action, as for app icons: the avatar row is deleted before its image.
  image_id uuid not null references images (id),
  source_url text not null check (char_length(source_url) <= 2048 and source_url ~ '^https?://'),
  fetched_at timestamptz not null
);

create index user_avatars_image_id_idx on user_avatars (image_id);
