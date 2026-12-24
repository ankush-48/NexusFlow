-- Comments and uploads outlive membership, so they reference the account instead.
ALTER TABLE comments DROP CONSTRAINT comments_org_id_author_id_fkey;
ALTER TABLE comments ADD CONSTRAINT comments_author_id_fkey FOREIGN KEY (author_id) REFERENCES users(id);
ALTER TABLE attachments DROP CONSTRAINT attachments_org_id_uploader_fkey;
ALTER TABLE attachments ADD CONSTRAINT attachments_uploader_fkey FOREIGN KEY (uploader) REFERENCES users(id);
CREATE INDEX tasks_org_updated_idx ON tasks(org_id,updated_at DESC,id);
