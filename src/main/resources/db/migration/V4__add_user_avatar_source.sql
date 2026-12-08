-- Avatars can also come from the LDAP directory (binary photo), which has no URL.
alter table user_avatars add column source text not null default 'PICTURE_URL'
  check (source in ('PICTURE_URL', 'DIRECTORY'));
alter table user_avatars alter column source drop default;
alter table user_avatars alter column source_url drop not null;
alter table user_avatars drop constraint user_avatars_source_url_check;
alter table user_avatars add constraint user_avatars_source_url_matches_source check (
  (source = 'PICTURE_URL' and source_url is not null and char_length(source_url) <= 2048 and source_url ~ '^https?://')
  or (source = 'DIRECTORY' and source_url is null));
