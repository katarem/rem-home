create table images (
  id uuid primary key,
  content_type text not null check (content_type in ('image/png', 'image/jpeg', 'image/gif', 'image/webp', 'image/svg+xml', 'image/x-icon')),
  content bytea not null,
  sha256 text not null check (char_length(sha256) = 64),
  size_bytes integer not null check (size_bytes > 0),
  created_at timestamptz not null default now()
);

create table apps (
  id uuid primary key,
  name text not null check (char_length(name) between 1 and 100),
  url text not null check (char_length(url) <= 2048 and url ~ '^https?://'),
  description text not null default '' check (char_length(description) <= 500),
  sort_order integer not null default 0,
  open_in_new_tab boolean not null default false,
  icon_mode text not null default 'AUTO' check (icon_mode in ('AUTO', 'DASHBOARD_ICON', 'URL', 'UPLOAD')),
  icon_ref text,
  -- No "on delete" action: deleting an image still in use fails instead of leaving an app the domain cannot load.
  -- The application detaches an image from its app before deleting it.
  icon_image_id uuid references images (id),
  icon_updated_at timestamptz,
  created_at timestamptz not null default now(),
  updated_at timestamptz not null default now(),
  constraint apps_icon_ref_matches_mode check ((icon_mode in ('DASHBOARD_ICON', 'URL')) = (icon_ref is not null)),
  constraint apps_icon_image_has_update_time check ((icon_image_id is null) = (icon_updated_at is null)),
  constraint apps_uploaded_icon_has_image check (icon_mode <> 'UPLOAD' or icon_image_id is not null)
);

create index apps_icon_image_id_idx on apps (icon_image_id);
create index apps_sort_order_name_idx on apps (sort_order, name);

create table app_required_groups (
  app_id uuid not null references apps (id) on delete cascade,
  group_name text not null check (char_length(group_name) between 1 and 200),
  primary key (app_id, group_name)
);

create table settings (
  id smallint primary key default 1 check (id = 1),
  welcome_message text not null default '' check (char_length(welcome_message) <= 500),
  -- No "on delete" action, as for app icons: the wallpaper is detached before its image is deleted.
  wallpaper_image_id uuid references images (id),
  updated_at timestamptz not null default now()
);

create index settings_wallpaper_image_id_idx on settings (wallpaper_image_id);

insert into settings (id) values (1);
