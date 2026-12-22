-- =====================================================================
-- BossAI 智能招聘平台 —— 初始化数据（字典 / 地区 / 职位分类 / 套餐 / 模板 / 后台 RBAC）
-- 前置：已执行 01_init_schema.sql
-- 说明：
--   1) 默认后台账号 admin；运行时通过 psql 隐藏提示设置初始密码（至少 12 位），首次登录必须修改
--   2) 所有 INSERT 均带 ON CONFLICT DO NOTHING，可重复执行
--   3) 短信、支付 Mock 开关默认开启，生产环境请在 sys_config 中关闭
-- =====================================================================

\prompt -1 '请输入初始后台管理员密码（至少 12 位）: ' boss_admin_password
SELECT length(:'boss_admin_password') >= 12 AS boss_admin_password_valid \gset
\if :boss_admin_password_valid
\else
\echo '初始管理员密码至少需要 12 位。'
\quit
\endif
\unset boss_admin_password_valid

SET TIME ZONE 'Asia/Shanghai';
CREATE EXTENSION IF NOT EXISTS pgcrypto;

-- ---------------------------------------------------------------------
-- 1. 行政区划（示例数据：热门省市区，完整数据可由民政部区划数据导入）
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.sys_region (code, parent_code, name, level, pinyin, hot) VALUES
('110000','0','北京市',1,'beijingshi',1),
('110100','110000','北京市',2,'beijingshi',1),
('110101','110100','东城区',3,'dongchengqu',0),
('110105','110100','朝阳区',3,'chaoyangqu',1),
('110108','110100','海淀区',3,'haidianqu',1),
('120000','0','天津市',1,'tianjinshi',0),
('120100','120000','天津市',2,'tianjinshi',0),
('120101','120100','和平区',3,'hepingqu',0),
('310000','0','上海市',1,'shanghaishi',1),
('310100','310000','上海市',2,'shanghaishi',1),
('310101','310100','黄浦区',3,'huangpuqu',0),
('310104','310100','徐汇区',3,'xuhuiqu',1),
('310115','310100','浦东新区',3,'pudongxinqu',1),
('320000','0','江苏省',1,'jiangsusheng',0),
('320100','320000','南京市',2,'nanjingshi',1),
('320102','320100','玄武区',3,'xuanwuqu',0),
('320500','320000','苏州市',2,'suzhoushi',1),
('320505','320500','虎丘区',3,'huqiuqu',0),
('330000','0','浙江省',1,'zhejiangsheng',0),
('330100','330000','杭州市',2,'hangzhoushi',1),
('330106','330100','西湖区',3,'xihuqu',0),
('330108','330100','滨江区',3,'binjiangqu',1),
('350000','0','福建省',1,'fujiansheng',0),
('350200','350000','厦门市',2,'xiamenshi',0),
('350203','350200','思明区',3,'simingqu',0),
('370000','0','山东省',1,'shandongsheng',0),
('370200','370000','青岛市',2,'qingdaoshi',0),
('370202','370200','市南区',3,'shinanqu',0),
('410000','0','河南省',1,'henansheng',0),
('410100','410000','郑州市',2,'zhengzhoushi',0),
('410105','410100','金水区',3,'jinshuiqu',0),
('420000','0','湖北省',1,'hubeisheng',0),
('420100','420000','武汉市',2,'wuhanshi',1),
('420106','420100','武昌区',3,'wuchangqu',0),
('430000','0','湖南省',1,'hunansheng',0),
('430100','430000','长沙市',2,'changshashi',0),
('430104','430100','岳麓区',3,'yueluqu',0),
('440000','0','广东省',1,'guangdongsheng',1),
('440100','440000','广州市',2,'guangzhoushi',1),
('440104','440100','越秀区',3,'yuexiuqu',0),
('440106','440100','天河区',3,'tianhequ',1),
('440300','440000','深圳市',2,'shenzhenshi',1),
('440304','440300','福田区',3,'futianqu',1),
('440305','440300','南山区',3,'nanshanqu',1),
('440306','440300','宝安区',3,'baoanqu',0),
('510000','0','四川省',1,'sichuansheng',0),
('510100','510000','成都市',2,'chengdoushi',1),
('510104','510100','锦江区',3,'jinjiangqu',0),
('510107','510100','武侯区',3,'wuhouqu',0),
('610000','0','陕西省',1,'shaanxisheng',0),
('610100','610000','西安市',2,'xianshi',0),
('610113','610100','雁塔区',3,'yantaqu',0)
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 2. 数据字典
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.sys_dict_type (dict_type, dict_name, remark) VALUES
('industry','行业','企业所属行业'),
('company_scale','企业规模',''),
('company_stage','融资阶段',''),
('degree','学历',''),
('experience','工作经验',''),
('job_type','职位类型',''),
('job_status','求职状态',''),
('welfare','福利标签',''),
('report_reason','举报原因',''),
('member_role','企业成员角色','')
ON CONFLICT (dict_type) DO NOTHING;

INSERT INTO boss_ops.sys_dict_item (dict_type, dict_value, dict_label, sort) VALUES
-- 行业
('industry','internet','互联网/IT',1),
('industry','ecommerce','电子商务',2),
('industry','enterprise_service','企业服务',3),
('industry','finance','金融',4),
('industry','education','教育培训',5),
('industry','healthcare','医疗健康',6),
('industry','smart_hardware','智能硬件',7),
('industry','auto','汽车',8),
('industry','real_estate','房地产/建筑',9),
('industry','logistics','物流/仓储',10),
('industry','media','文化/传媒',11),
('industry','consumer','消费品',12),
('industry','manufacturing','制造业',13),
-- 规模
('company_scale','0-20','0-20人',1),
('company_scale','20-99','20-99人',2),
('company_scale','100-499','100-499人',3),
('company_scale','500-999','500-999人',4),
('company_scale','1000-9999','1000-9999人',5),
('company_scale','10000+','10000人以上',6),
-- 融资阶段
('company_stage','none','未融资',1),
('company_stage','angel','天使轮',2),
('company_stage','a','A轮',3),
('company_stage','b','B轮',4),
('company_stage','c','C轮',5),
('company_stage','d_plus','D轮及以上',6),
('company_stage','listed','已上市',7),
('company_stage','no_need','不需要融资',8),
-- 学历
('degree','0','不限',1),
('degree','1','初中及以下',2),
('degree','2','高中/中专',3),
('degree','3','大专',4),
('degree','4','本科',5),
('degree','5','硕士',6),
('degree','6','博士',7),
-- 经验
('experience','0','不限',1),
('experience','1','在校/应届',2),
('experience','2','1年以内',3),
('experience','3','1-3年',4),
('experience','4','3-5年',5),
('experience','5','5-10年',6),
('experience','6','10年以上',7),
-- 职位类型
('job_type','1','全职',1),
('job_type','2','兼职',2),
('job_type','3','实习',3),
-- 求职状态
('job_status','0','离职-随时到岗',1),
('job_status','1','在职-月内到岗',2),
('job_status','2','在职-考虑机会',3),
('job_status','3','在职-暂不考虑',4),
-- 福利
('welfare','wuxian_yijin','五险一金',1),
('welfare','nianzhong','年终奖',2),
('welfare','jixiao','绩效奖金',3),
('welfare','nianjia','带薪年假',4),
('welfare','tanxing','弹性工作',5),
('welfare','cancan','餐补',6),
('welfare','fangbu','房补',7),
('welfare','tijian','定期体检',8),
('welfare','jieri','节日福利',9),
('welfare','linghua','零食下午茶',10),
('welfare','gupiao','股票期权',11),
('welfare','yiliao','补充医疗保险',12),
('welfare','lvyou','员工旅游',13),
('welfare','peixun','技能培训',14),
('welfare','banche','免费班车',15),
-- 举报原因
('report_reason','fake_job','虚假职位',1),
('report_reason','salary_fake','薪资不实',2),
('report_reason','fraud','传销/诈骗',3),
('report_reason','porn','色情低俗',4),
('report_reason','harass','广告骚扰',5),
('report_reason','illegal_fee','违规收费',6),
('report_reason','company_fake','企业信息不实',7),
('report_reason','other','其他',8),
-- 企业成员角色
('member_role','1','企业管理员',1),
('member_role','2','HR',2),
('member_role','3','面试官',3)
ON CONFLICT (dict_type, dict_value) DO NOTHING;

-- ---------------------------------------------------------------------
-- 3. 职位分类（二级）
-- ---------------------------------------------------------------------
INSERT INTO boss_job.job_category (parent_id, code, name, level, sort) VALUES
(0,'C100','技术研发',1,1),
(0,'C200','产品',1,2),
(0,'C300','设计',1,3),
(0,'C400','运营',1,4),
(0,'C500','销售',1,5),
(0,'C600','人力/行政',1,6),
(0,'C700','财务',1,7),
(0,'C800','市场',1,8),
(0,'C900','客服',1,9),
(0,'C1000','生产制造',1,10)
ON CONFLICT (code) DO NOTHING;

INSERT INTO boss_job.job_category (parent_id, code, name, level, sort)
SELECT p.id, v.code, v.name, 2, v.sort
FROM (VALUES
    ('C100','C1001','Java开发',1),
    ('C100','C1002','前端开发',2),
    ('C100','C1003','后端开发(其他)',3),
    ('C100','C1004','测试工程师',4),
    ('C100','C1005','运维工程师',5),
    ('C100','C1006','算法工程师',6),
    ('C100','C1007','移动端开发',7),
    ('C100','C1008','大数据开发',8),
    ('C200','C2001','产品经理',1),
    ('C200','C2002','产品助理',2),
    ('C300','C3001','UI设计师',1),
    ('C300','C3002','交互设计师',2),
    ('C300','C3003','视觉设计师',3),
    ('C400','C4001','用户运营',1),
    ('C400','C4002','内容运营',2),
    ('C400','C4003','新媒体运营',3),
    ('C400','C4004','电商运营',4),
    ('C500','C5001','销售顾问',1),
    ('C500','C5002','大客户销售',2),
    ('C500','C5003','销售经理',3),
    ('C600','C6001','HRBP',1),
    ('C600','C6002','招聘专员',2),
    ('C600','C6003','行政专员',3),
    ('C700','C7001','会计',1),
    ('C700','C7002','财务分析',2),
    ('C800','C8001','市场推广',1),
    ('C800','C8002','品牌经理',2),
    ('C900','C9001','客服专员',1),
    ('C900','C9002','客服主管',2),
    ('C1000','C10001','普工/操作工',1),
    ('C1000','C10002','质量管理',2)
) AS v(parent_code, code, name, sort)
JOIN boss_job.job_category p ON p.code = v.parent_code
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 4. 套餐商品（金额单位：分）
-- ---------------------------------------------------------------------
INSERT INTO boss_payment.pay_package (code, name, user_type, package_type, price, original_price, duration_days, quantity, grant_config, description, sort) VALUES
('SEEKER_VIP_MONTH','求职VIP·月卡',1,1,2900,3900,30,1,'{"chatDaily":100,"resumeTop":3,"customGreeting":3,"vipBadge":true,"priority":true}','每日沟通上限提升至100次，简历置顶3次',1),
('SEEKER_VIP_QUARTER','求职VIP·季卡',1,1,6800,11700,90,1,'{"chatDaily":100,"resumeTop":10,"customGreeting":3,"vipBadge":true,"priority":120}','折合22.7元/月，简历置顶10次',2),
('SEEKER_VIP_YEAR','求职VIP·年卡',1,1,19800,46800,365,1,'{"chatDaily":150,"resumeTop":48,"customGreeting":3,"vipBadge":true,"priority":true}','折合16.5元/月，全年权益',3),
('RECRUITER_VIP_MONTH','招聘VIP·月卡',2,1,19900,29900,30,1,'{"jobQuota":30,"coinPerDay":20,"resumeDownload":5,"advancedSearch":true,"refreshDaily":3}','在线职位30个，每日赠20直豆，含5张简历下载券',10),
('RECRUITER_VIP_QUARTER','招聘VIP·季卡',2,1,49900,89700,90,1,'{"jobQuota":80,"coinPerDay":20,"resumeDownload":15,"advancedSearch":true,"refreshDaily":3}','在线职位80个，每日赠20直豆，含15张简历下载券',11),
('RECRUITER_VIP_YEAR','招聘VIP·年卡',2,1,149900,358800,365,1,'{"jobQuota":200,"coinPerDay":30,"resumeDownload":60,"advancedSearch":true,"refreshDaily":5}','在线职位200个，每日赠30直豆，含60张简历下载券',12),
('COIN_100','直豆 100',2,2,1000,1000,0,100,'{"coin":100}','10元=100直豆',20),
('COIN_600','直豆 600（赠60）',2,2,5000,6000,0,600,'{"coin":600}','50元=600直豆',21),
('COIN_1300','直豆 1300（赠150）',2,2,10000,13000,0,1300,'{"coin":1300}','100元=1300直豆',22),
('JOB_TOP_CARD','职位置顶卡',2,3,3000,3000,1,1,'{"topCard":1}','职位置顶24小时，曝光加权',30),
('JOB_URGENT_CARD','职位加急卡',2,3,1500,1500,1,1,'{"urgentCard":1}','职位加急标识24小时',31),
('JOB_REFRESH_CARD','职位刷新卡（5次）',2,3,500,500,0,5,'{"refreshCard":5}','额外刷新职位5次',32),
('RESUME_DOWNLOAD_VOUCHER','简历下载券',2,3,2000,2000,0,1,'{"resumeDownload":1}','下载1份附件简历',33)
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 5. 管理后台：管理员 / 角色 / 菜单 / 角色菜单
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.sys_admin (id, username, password, nickname, email, status) VALUES
(1,'admin', crypt(:'boss_admin_password', gen_salt('bf', 10)), '超级管理员', 'admin@bossai.local', 0)
ON CONFLICT (username) DO NOTHING;
SELECT setval(pg_get_serial_sequence('boss_ops.sys_admin','id'), GREATEST((SELECT MAX(id) FROM boss_ops.sys_admin), 1));

INSERT INTO boss_ops.sys_role (id, role_code, role_name, remark) VALUES
(1,'SUPER_ADMIN','超级管理员','全部权限'),
(2,'AUDITOR','审核专员','企业/职位审核、举报工单、敏感词'),
(3,'OPERATOR','运营专员','内容运营、推送、数据看板'),
(4,'FINANCE','财务人员','套餐、订单、退款、收入报表'),
(5,'CS','客服','只读查询用户/企业/职位/订单，处理反馈')
ON CONFLICT (role_code) DO NOTHING;
SELECT setval(pg_get_serial_sequence('boss_ops.sys_role','id'), GREATEST((SELECT MAX(id) FROM boss_ops.sys_role), 1));

INSERT INTO boss_ops.sys_admin_role (admin_id, role_id)
SELECT a.id, r.id FROM boss_ops.sys_admin a, boss_ops.sys_role r
WHERE a.username = 'admin' AND r.role_code = 'SUPER_ADMIN'
ON CONFLICT (admin_id, role_id) DO NOTHING;

INSERT INTO boss_ops.sys_menu (id, parent_id, menu_type, name, path, component, perms, icon, sort, visible, status) VALUES
(1,0,2,'工作台','/dashboard','dashboard/index','dashboard:view','Odometer',1,0,0),

(10,0,1,'用户管理','/user',NULL,NULL,'User',10,0,0),
(11,10,2,'求职者管理','seeker','user/seeker/index','user:seeker:list','',1,0,0),
(111,11,3,'求职者详情',NULL,NULL,'user:seeker:detail','',1,1,0),
(112,11,3,'修改状态',NULL,NULL,'user:seeker:status','',2,1,0),
(113,11,3,'导出',NULL,NULL,'user:seeker:export','',3,1,0),
(12,10,2,'招聘者管理','recruiter','user/recruiter/index','user:recruiter:list','',2,0,0),
(121,12,3,'修改状态',NULL,NULL,'user:recruiter:status','',1,1,0),
(13,10,2,'处罚记录','punishment','user/punishment/index','user:punishment:list','',3,0,0),
(131,13,3,'解除处罚',NULL,NULL,'user:punishment:revoke','',1,1,0),

(20,0,1,'企业中心','/company',NULL,NULL,'OfficeBuilding',20,0,0),
(21,20,2,'认证审核','cert-audit','company/cert-audit/index','company:audit:list','',1,0,0),
(211,21,3,'审核操作',NULL,NULL,'company:audit:review','',1,1,0),
(22,20,2,'企业库','list','company/list/index','company:list','',2,0,0),
(221,22,3,'企业禁用/启用',NULL,NULL,'company:status','',1,1,0),
(222,22,3,'强制下架职位',NULL,NULL,'company:force-offline','',2,1,0),

(30,0,1,'职位中心','/job',NULL,NULL,'Briefcase',30,0,0),
(31,30,2,'职位审核','audit','job/audit/index','job:audit:list','',1,0,0),
(311,31,3,'审核操作',NULL,NULL,'job:audit:review','',1,1,0),
(32,30,2,'全量职位','list','job/list/index','job:list','',2,0,0),
(321,32,3,'强制下线/恢复',NULL,NULL,'job:force','',1,1,0),
(322,32,3,'置顶管理',NULL,NULL,'job:top','',2,1,0),
(33,30,2,'职位分类','category','job/category/index','job:category:list','',3,0,0),
(331,33,3,'分类维护',NULL,NULL,'job:category:edit','',1,1,0),

(40,0,1,'风控中心','/risk',NULL,NULL,'Warning',40,0,0),
(41,40,2,'举报工单','report','risk/report/index','risk:report:list','',1,0,0),
(411,41,3,'处理工单',NULL,NULL,'risk:report:handle','',1,1,0),
(42,40,2,'敏感词库','sensitive-word','risk/sensitive-word/index','risk:sensitive:list','',2,0,0),
(421,42,3,'敏感词维护',NULL,NULL,'risk:sensitive:edit','',1,1,0),
(43,40,2,'聊天质检','chat-inspect','risk/chat-inspect/index','risk:chat:inspect','',3,0,0),
(44,40,2,'简历抽检','resume-inspect','risk/resume-inspect/index','risk:resume:inspect','',4,0,0),

(50,0,1,'商业化','/trade',NULL,NULL,'Wallet',50,0,0),
(51,50,2,'套餐管理','package','trade/package/index','trade:package:list','',1,0,0),
(511,51,3,'套餐维护',NULL,NULL,'trade:package:edit','',1,1,0),
(52,50,2,'订单管理','order','trade/order/index','trade:order:list','',2,0,0),
(521,52,3,'关单/补单',NULL,NULL,'trade:order:operate','',1,1,0),
(53,50,2,'退款管理','refund','trade/refund/index','trade:refund:list','',3,0,0),
(531,53,3,'退款操作',NULL,NULL,'trade:refund:operate','',1,1,0),
(54,50,2,'资产流水','asset-log','trade/asset-log/index','trade:asset:list','',4,0,0),
(55,50,2,'收入报表','revenue','trade/revenue/index','trade:revenue:view','',5,0,0),

(60,0,1,'运营中心','/cms',NULL,NULL,'Picture',60,0,0),
(61,60,2,'Banner管理','banner','cms/banner/index','cms:banner:list','',1,0,0),
(611,61,3,'Banner维护',NULL,NULL,'cms:banner:edit','',1,1,0),
(62,60,2,'热门搜索词','hot-word','cms/hot-word/index','cms:hotword:list','',2,0,0),
(621,62,3,'热词维护',NULL,NULL,'cms:hotword:edit','',1,1,0),
(63,60,2,'文章资讯','article','cms/article/index','cms:article:list','',3,0,0),
(631,63,3,'文章维护',NULL,NULL,'cms:article:edit','',1,1,0),
(64,60,2,'常见问题','faq','cms/faq/index','cms:faq:list','',4,0,0),
(65,60,2,'意见反馈','feedback','cms/feedback/index','cms:feedback:list','',5,0,0),
(66,60,2,'推送公告','push','cms/push/index','cms:push:list','',6,0,0),
(661,66,3,'发起推送',NULL,NULL,'cms:push:send','',1,1,0),

(70,0,1,'数据中心','/stat',NULL,NULL,'DataLine',70,0,0),
(71,70,2,'数据看板','dashboard','stat/dashboard/index','stat:dashboard:view','',1,0,0),
(711,71,3,'导出报表',NULL,NULL,'stat:export','',1,1,0),

(80,0,1,'系统管理','/system',NULL,NULL,'Setting',80,0,0),
(81,80,2,'管理员','admin','system/admin/index','system:admin:list','',1,0,0),
(811,81,3,'管理员维护',NULL,NULL,'system:admin:edit','',1,1,0),
(82,80,2,'角色权限','role','system/role/index','system:role:list','',2,0,0),
(821,82,3,'角色维护',NULL,NULL,'system:role:edit','',1,1,0),
(83,80,2,'菜单管理','menu','system/menu/index','system:menu:list','',3,0,0),
(831,83,3,'菜单维护',NULL,NULL,'system:menu:edit','',1,1,0),
(84,80,2,'字典管理','dict','system/dict/index','system:dict:list','',4,0,0),
(841,84,3,'字典维护',NULL,NULL,'system:dict:edit','',1,1,0),
(85,80,2,'地区管理','region','system/region/index','system:region:list','',5,0,0),
(851,85,3,'地区维护',NULL,NULL,'system:region:edit','',1,1,0),
(86,80,2,'参数配置','config','system/config/index','system:config:list','',6,0,0),
(861,86,3,'参数维护',NULL,NULL,'system:config:edit','',1,1,0),
(87,80,2,'消息模板','template','system/template/index','system:template:list','',7,0,0),
(871,87,3,'模板维护',NULL,NULL,'system:template:edit','',1,1,0),
(88,80,2,'App版本','app-version','system/app-version/index','system:version:list','',8,0,0),
(881,88,3,'版本维护',NULL,NULL,'system:version:edit','',1,1,0),
(89,80,2,'操作日志','operation-log','system/operation-log/index','system:oplog:list','',9,0,0),
(90,80,2,'登录日志','login-log','system/login-log/index','system:loginlog:list','',10,0,0)
ON CONFLICT (id) DO NOTHING;
SELECT setval(pg_get_serial_sequence('boss_ops.sys_menu','id'), GREATEST((SELECT MAX(id) FROM boss_ops.sys_menu), 1000));

-- 超管拥有全部菜单
INSERT INTO boss_ops.sys_role_menu (role_id, menu_id)
SELECT 1, id FROM boss_ops.sys_menu
ON CONFLICT (role_id, menu_id) DO NOTHING;

-- 审核专员
INSERT INTO boss_ops.sys_role_menu (role_id, menu_id)
SELECT 2, id FROM boss_ops.sys_menu WHERE id IN (
  1, 20,21,211,22,221,222, 30,31,311,32,321,322,33,331,
  40,41,411,42,421,43,44
) ON CONFLICT (role_id, menu_id) DO NOTHING;

-- 运营专员
INSERT INTO boss_ops.sys_role_menu (role_id, menu_id)
SELECT 3, id FROM boss_ops.sys_menu WHERE id IN (
  1, 42,421, 60,61,611,62,621,63,631,64,65,66,661, 70,71,711
) ON CONFLICT (role_id, menu_id) DO NOTHING;

-- 财务人员
INSERT INTO boss_ops.sys_role_menu (role_id, menu_id)
SELECT 4, id FROM boss_ops.sys_menu WHERE id IN (
  1, 50,51,52,521,53,531,54,55, 70,71,711
) ON CONFLICT (role_id, menu_id) DO NOTHING;

-- 客服（只读）
INSERT INTO boss_ops.sys_role_menu (role_id, menu_id)
SELECT 5, id FROM boss_ops.sys_menu WHERE id IN (
  1, 11,12,13, 22, 32, 41, 44, 52, 65
) ON CONFLICT (role_id, menu_id) DO NOTHING;

-- ---------------------------------------------------------------------
-- 6. 系统参数
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.sys_config (config_key, config_value, config_name, remark) VALUES
('limit.chat.apply.daily','20','求职者每日发起沟通上限(免费)',''),
('limit.chat.apply.vip','100','求职者每日发起沟通上限(VIP)',''),
('limit.apply.daily','100','求职者每日投递上限',''),
('limit.contact.exchange.daily','5','每日交换联系方式申请上限',''),
('limit.contact.exchange.vip','20','VIP每日交换联系方式申请上限',''),
('resume.free.refresh.daily','1','简历每日免费刷新次数',''),
('job.free.refresh.daily','1','职位每日免费刷新次数',''),
('job.online.days','30','职位上线有效期(天)','到期前3天提醒'),
('resume.view.coin.cost','1','招聘者查看完整在线简历消耗直豆',''),
('resume.view.dedup.days','7','同一招聘者查看同一简历计费去重天数',''),
('order.expire.minutes','30','订单未支付自动关闭时间(分钟)',''),
('sms.mock.enabled','true','短信Mock开关','本地/联调开启，生产关闭'),
('pay.mock.enabled','true','支付Mock开关','本地/联调开启，生产关闭'),
('audit.job.auto.enabled','false','职位自动审核开关','命中敏感词始终转人工'),
('im.sensitive.filter.enabled','true','IM敏感词过滤开关',''),
('max.attachment.resume.count','5','附件简历数量上限',''),
('resume.top.hours','24','简历置顶时长(小时)','')
ON CONFLICT (config_key) DO NOTHING;

-- ---------------------------------------------------------------------
-- 7. 消息模板（channel: 1站内信 2Push 3短信）
-- ---------------------------------------------------------------------
INSERT INTO boss_notification.ntc_template (code, channel, title_tpl, content_tpl, remark) VALUES
('SMS_LOGIN_CODE',3,NULL,'【BossAI】您的验证码为{{code}}，5分钟内有效，请勿泄露给他人。','登录/注册验证码'),
('SMS_INTERVIEW_REMIND',3,'面试提醒','【BossAI】您有一个{{jobTitle}}面试将于{{time}}开始，请提前做好准备。','面试前24h/1h提醒'),
('SMS_APPLICATION_RESULT',3,NULL,'【BossAI】您投递的「{{jobTitle}}」进展更新：{{statusText}}。','关键进展短信'),
('IN_APP_APPLICATION_STATUS',1,'求职进展更新','您对「{{jobTitle}}」的求职进展更新为：{{statusText}}。',''),
('IN_APP_AUDIT_RESULT',1,'审核结果通知','您的{{bizName}}审核结果：{{result}}。{{remark}}',''),
('IN_APP_SYSTEM_NOTICE',1,'系统公告','{{content}}',''),
('PUSH_NEW_MESSAGE',2,'{{senderName}}发来新消息','{{preview}}','离线IM推送'),
('PUSH_INTERVIEW_INVITE',2,'面试邀请','{{companyName}}邀请您参加「{{jobTitle}}」面试，请及时查看并确认',''),
('PUSH_APPLICATION_STATUS',2,'求职进展更新','「{{jobTitle}}」：{{statusText}}',''),
('PUSH_PAY_SUCCESS',2,'支付成功','您已成功购买「{{packageName}}」，权益已生效','')
ON CONFLICT (code) DO NOTHING;

-- 业务触发点模板（application / interview / im 对接）
INSERT INTO boss_notification.ntc_template (code, channel, title_tpl, content_tpl, remark) VALUES
('IN_APP_INTERVIEW_INVITE',1,'面试邀请','{{companyName}}邀请您参加「{{jobTitle}}」面试，时间：{{time}}，请及时查看并确认。','面试邀请站内信'),
('IN_APP_INTERVIEW_REPLY',1,'面试回复通知','{{candidateName}}对「{{jobTitle}}」的面试（{{time}}）{{action}}。','求职者回复面试'),
('IN_APP_INTERVIEW_UPDATE',1,'面试变更通知','{{companyName}}关于「{{jobTitle}}」的面试（原定 {{time}}）{{action}}，请及时查看。','招聘者变更/取消面试'),
('PUSH_INTERVIEW_REPLY',2,'面试回复通知','{{candidateName}}：{{action}}（「{{jobTitle}}」）',''),
('PUSH_INTERVIEW_UPDATE',2,'面试变更通知','「{{jobTitle}}」面试：{{action}}',''),
('IN_APP_NEW_APPLICATION',1,'收到新投递','{{candidateName}}投递了「{{jobTitle}}」，请及时查看候选人简历。','新投递通知招聘者'),
('PUSH_NEW_APPLICATION',2,'收到新投递','{{candidateName}} 投递了「{{jobTitle}}」','')
ON CONFLICT (code) DO NOTHING;

-- 支付/退款通知模板（boss-payment 对接；PAY_SUCCESS 渠道 1 已映射 IN_APP_PAY_SUCCESS，渠道 2 对应 PUSH_PAY_SUCCESS）
INSERT INTO boss_notification.ntc_template (code, channel, title_tpl, content_tpl, remark) VALUES
('IN_APP_PAY_SUCCESS',1,'支付成功','您已成功购买「{{packageName}}」，支付金额 {{payAmount}} 元，权益已生效。','订单支付成功站内信'),
('IN_APP_PAY_REFUND',1,'退款通知','您的订单「{{orderNo}}」已退款 {{refundAmount}} 元，相关权益已扣回。','订单退款站内信'),
('PUSH_PAY_REFUND',2,'退款通知','订单 {{orderNo}} 已退款 {{refundAmount}} 元','')
ON CONFLICT (code) DO NOTHING;

-- 面试提醒模板（面试开始前 24h/1h 定时提醒；渠道 1 站内信 / 2 Push / 3 短信）
INSERT INTO boss_notification.ntc_template (code, channel, title_tpl, content_tpl, remark) VALUES
('IN_APP_INTERVIEW_REMIND',1,'面试提醒','您有一个「{{jobTitle}}」面试将于 {{time}} 开始，请提前做好准备。','面试前24h/1h提醒站内信'),
('PUSH_INTERVIEW_REMIND',2,'面试提醒','「{{jobTitle}}」面试将于 {{time}} 开始，请提前做好准备','面试前24h/1h提醒Push')
ON CONFLICT (code) DO NOTHING;

-- ---------------------------------------------------------------------
-- 8. 敏感词示例（word_type: 1通用 2招聘违规 3色情 4广告引流 5自定义；action: 1替换 2拦截 3转人工）
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.sys_sensitive_word (word, word_type, action, remark) VALUES
('刷单',2,2,'招聘欺诈'),
('兼职刷单',2,2,'招聘欺诈'),
('代练',2,2,'招聘欺诈'),
('传销',2,2,'违法'),
('培训贷',2,2,'违规收费'),
('付费内推',2,2,'违规收费'),
('包就业',2,2,'虚假承诺'),
('包过',2,2,'虚假承诺'),
('色情',3,2,'低俗'),
('博彩',2,2,'违法'),
('办理信用卡',2,3,'广告嫌疑'),
('加我微信',4,3,'站外引流-转人工'),
('加微信',4,3,'站外引流-转人工'),
('微信号',4,3,'站外引流-转人工'),
('QQ号',4,3,'站外引流-转人工'),
('贷款',2,3,'金融风险-转人工')
ON CONFLICT (word) DO NOTHING;

-- ---------------------------------------------------------------------
-- 9. 运营初始内容
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.cms_hot_word (word, sort) VALUES
('Java开发',1),('前端开发',2),('产品经理',3),('新媒体运营',4),('销售',5),
('测试工程师',6),('数据分析',7),('人事专员',8),('UI设计师',9),('客服',10)
ON CONFLICT (word) DO NOTHING;

INSERT INTO boss_ops.cms_faq (question, answer, category, sort) VALUES
('如何与招聘者沟通？','在职位详情页点击「立即沟通」即可发起会话，与招聘者在线直聊。沟通次数受每日上限限制。','job',1),
('企业认证需要哪些材料？','需提供企业全称、统一社会信用代码、营业执照照片、行业、规模及企业地址等信息，审核通常在24小时内完成。','company',2),
('为什么职位审核未通过？','常见原因包括：薪资范围不合理、职位描述含敏感词或虚假承诺、企业信息不一致等。可在职位管理查看驳回原因并修改重提。','job',3),
('购买的会员/直豆可以退款吗？','虚拟商品一经发放原则上不支持退款；如遇重复扣款或系统异常，可在订单页申请售后，由平台核实后处理。','pay',4)
ON CONFLICT DO NOTHING;

INSERT INTO boss_ops.cms_banner (title, position, image_url, link_type, link_value, sort, status) VALUES
('金三银四 春招节','app_home','/static/banner/spring-festival.png',0,NULL,1,0),
('名企直聘专场','home_top','/static/banner/top-company.png',4,'/articles/1',2,0)
ON CONFLICT DO NOTHING;

-- ---------------------------------------------------------------------
-- 10. 默认 App 版本
-- ---------------------------------------------------------------------
INSERT INTO boss_ops.sys_app_version (platform, version_name, version_code, download_url, force_update, release_note, status, published_at) VALUES
('android','1.0.0',100,'',0,'首个版本：职位搜索推荐、直聊、简历、投递与面试',0,now()),
('ios','1.0.0',100,'',0,'首个版本：职位搜索推荐、直聊、简历、投递与面试',0,now())
ON CONFLICT (platform, version_code) DO NOTHING;

-- =====================================================================
-- 初始化完成。提示：后台账号 admin；初始密码由 psql 隐藏提示设置，登录后请立即修改密码；
-- 测试数据（企业、职位、测试用户）请通过接口或联调脚本创建，避免加密字段与真实环境不一致。
-- =====================================================================
