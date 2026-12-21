ALTER TABLE sys_notice add (notice_scope varchar2(8) default 'ALL' not null, target_ids clob);
