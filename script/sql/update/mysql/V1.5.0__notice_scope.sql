ALTER TABLE sys_notice add column notice_scope varchar(8) not null default 'ALL', add column target_ids longtext;
