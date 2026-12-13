-- Run after the RuoYi base schema. Existing business tables and records are preserved.
CREATE TABLE IF NOT EXISTS sys_student (
    id BIGINT NOT NULL AUTO_INCREMENT,
    student_name VARCHAR(30) DEFAULT '',
    student_age INT,
    student_sex CHAR(1),
    student_class VARCHAR(50) DEFAULT '',
    create_time DATETIME,
    PRIMARY KEY (id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='学生信息';

CREATE TABLE IF NOT EXISTS sys_checked_in (
    id BIGINT NOT NULL AUTO_INCREMENT,
    user_id BIGINT NOT NULL,
    time DATETIME NOT NULL,
    PRIMARY KEY (id),
    KEY idx_checked_in_user_time (user_id, time)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COMMENT='考勤打卡';

-- Existing installations can have different auto-generated menu IDs.
START TRANSACTION;
INSERT INTO sys_menu (menu_name, parent_id, order_num, url, menu_type, perms, icon, create_by, create_time)
SELECT '考勤打卡', 1, 20, '/system/checkedin', 'C', 'system:checkedin:view', 'fa fa-calendar-check-o', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE url = '/system/checkedin');
INSERT INTO sys_menu (menu_name, parent_id, order_num, url, menu_type, perms, icon, create_by, create_time)
SELECT '学生信息', 1, 21, '/system/student', 'C', 'system:student:view', 'fa fa-graduation-cap', 'admin', NOW()
FROM DUAL WHERE NOT EXISTS (SELECT 1 FROM sys_menu WHERE url = '/system/student');

INSERT INTO sys_menu (menu_name, parent_id, order_num, url, menu_type, perms, create_by, create_time)
SELECT button.label, parent.menu_id, button.position, '#', 'F',
       CONCAT(button.module, ':', button.action), 'admin', NOW()
FROM (
    SELECT 'system:checkedin' module, '/system/checkedin' path, '考勤查询' label, 'list' action, 1 position
    UNION ALL SELECT 'system:checkedin', '/system/checkedin', '人脸打卡', 'add', 2
    UNION ALL SELECT 'system:checkedin', '/system/checkedin', '人脸登记', 'enroll', 3
    UNION ALL SELECT 'system:checkedin', '/system/checkedin', '手工补录', 'manual', 4
    UNION ALL SELECT 'system:checkedin', '/system/checkedin', '考勤修改', 'edit', 5
    UNION ALL SELECT 'system:checkedin', '/system/checkedin', '考勤删除', 'remove', 6
    UNION ALL SELECT 'system:checkedin', '/system/checkedin', '考勤导出', 'export', 7
    UNION ALL SELECT 'system:student', '/system/student', '学生查询', 'list', 1
    UNION ALL SELECT 'system:student', '/system/student', '学生新增', 'add', 2
    UNION ALL SELECT 'system:student', '/system/student', '学生修改', 'edit', 3
    UNION ALL SELECT 'system:student', '/system/student', '学生删除', 'remove', 4
    UNION ALL SELECT 'system:student', '/system/student', '学生导出', 'export', 5
) AS button
JOIN sys_menu AS parent ON parent.url = button.path
WHERE NOT EXISTS (
    SELECT 1 FROM sys_menu AS existing
    WHERE existing.perms = CONCAT(button.module, ':', button.action)
);
COMMIT;
