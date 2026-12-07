-- No "on delete" action, as for the wallpaper: the favicon is detached before its image is deleted.
alter table settings add column favicon_image_id uuid references images (id);

create index settings_favicon_image_id_idx on settings (favicon_image_id);
