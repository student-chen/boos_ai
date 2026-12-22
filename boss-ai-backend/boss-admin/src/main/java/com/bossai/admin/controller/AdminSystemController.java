package com.bossai.admin.controller;

import com.bossai.admin.security.RequirePerm;
import com.bossai.admin.support.AdminSupport;
import com.bossai.admin.support.RemoteClient;
import com.bossai.common.exception.BizException;
import com.bossai.common.exception.ErrorCode;
import com.bossai.common.result.Result;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/admin/v1")
@RequiredArgsConstructor
public class AdminSystemController {

    private final AdminSupport support;
    private final RemoteClient remoteClient;
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder();

    // ------------------------------------------------------------------ 管理员

    @GetMapping("/admins")
    @RequirePerm("system:admin:list")
    public Result<Map<String, Object>> admins(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        params.put("status", AdminSupport.intVal(q, "status"));
        return Result.ok(support.pageXml("admin.system.admins_count", "admin.system.admins_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/admins")
    @RequirePerm("system:admin:edit")
    public Result<Map<String, Object>> createAdmin(@RequestBody Map<String, Object> b) {
        String username = AdminSupport.require(b, "username", "账号");
        String password = AdminSupport.require(b, "password", "密码");
        String nickname = AdminSupport.strOr(b, "nickname", username);
        if (password.length() < 6) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码长度至少 6 位");
        }
        if (support.xmlCount("admin.system.createAdmin_3", username) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "账号已存在");
        }
        Long id = support.xmlInsert("admin.system.createAdmin_2", username, encoder.encode(password), nickname, AdminSupport.strOr(b, "avatar", ""), AdminSupport.str(b, "email"));
        saveAdminRoles(id, b);
        return Result.ok(support.xmlOne("admin.system.createAdmin_1", id));
    }

    @PutMapping("/admins/{id}")
    @RequirePerm("system:admin:edit")
    public Result<Map<String, Object>> updateAdmin(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireAdmin(id);
        support.xmlUpdate("admin.system.updateAdmin_2", AdminSupport.str(b, "nickname"), AdminSupport.str(b, "email"), AdminSupport.str(b, "avatar"), id);
        if (b.containsKey("roleIds")) {
            saveAdminRoles(id, b);
        }
        return Result.ok(support.xmlOne("admin.system.updateAdmin_1", id));
    }

    @PutMapping("/admins/{id}/status")
    @RequirePerm("system:admin:edit")
    public Result<Map<String, Object>> adminStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireAdmin(id);
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 仅支持 0启用/1禁用");
        }
        support.xmlUpdate("admin.system.adminStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.system.adminStatus_1", id));
    }

    @PutMapping("/admins/{id}/password")
    @RequirePerm("system:admin:edit")
    public Result<Void> resetAdminPassword(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireAdmin(id);
        String pwd = AdminSupport.require(b, "password", "密码");
        if (pwd.length() < 6) {
            throw new BizException(ErrorCode.BAD_REQUEST, "密码长度至少 6 位");
        }
        support.xmlUpdate("admin.system.resetAdminPassword_1", encoder.encode(pwd), id);
        return Result.ok();
    }

    @PutMapping("/admins/{id}/roles")
    @RequirePerm("system:admin:edit")
    public Result<Map<String, Object>> setAdminRoles(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireAdmin(id);
        saveAdminRoles(id, b);
        return Result.ok(support.xmlOne("admin.system.setAdminRoles_1", id));
    }

    @DeleteMapping("/admins/{id}")
    @RequirePerm("system:admin:edit")
    public Result<Void> deleteAdmin(@PathVariable Long id) {
        requireAdmin(id);
        if (id == 1L) {
            throw new BizException(ErrorCode.BAD_REQUEST, "内置超级管理员不可删除");
        }
        support.xmlUpdate("admin.system.deleteAdmin_1", id);
        return Result.ok();
    }

    private void requireAdmin(Long id) {
        if (support.xmlOne("admin.system.requireAdmin_1", id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "管理员不存在");
        }
    }

    private void saveAdminRoles(Long adminId, Map<String, Object> b) {
        Object raw = b.get("roleIds");
        if (raw == null) {
            raw = b.get("roleId");
        }
        if (raw == null) {
            return;
        }
        List<Long> ids = toLongList(raw);
        support.xmlUpdate("admin.system.saveAdminRoles_2", adminId);
        for (Long rid : ids) {
            support.xmlUpdate("admin.system.saveAdminRoles_1", adminId, rid);
        }
    }

    // ------------------------------------------------------------------ 角色

    @GetMapping("/roles")
    @RequirePerm("system:role:list")
    public Result<Map<String, Object>> roles(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        return Result.ok(support.pageXml("admin.system.roles_count", "admin.system.roles_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/roles")
    @RequirePerm("system:role:edit")
    public Result<Map<String, Object>> createRole(@RequestBody Map<String, Object> b) {
        String code = AdminSupport.require(b, "roleCode", "角色编码");
        String name = AdminSupport.require(b, "roleName", "角色名称");
        if (support.xmlCount("admin.system.createRole_3", code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "角色编码已存在");
        }
        Long id = support.xmlInsert("admin.system.createRole_2", code, name, AdminSupport.intVal(b, "dataScope", 1), AdminSupport.strOr(b, "remark", ""));
        saveRoleMenus(id, b);
        return Result.ok(support.xmlOne("admin.system.createRole_1", id));
    }

    @PutMapping("/roles/{id}")
    @RequirePerm("system:role:edit")
    public Result<Map<String, Object>> updateRole(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRole(id);
        support.xmlUpdate("admin.system.updateRole_2", AdminSupport.str(b, "roleName"), AdminSupport.str(b, "remark"), AdminSupport.intVal(b, "dataScope"), id);
        if (b.containsKey("menuIds")) {
            saveRoleMenus(id, b);
        }
        return Result.ok(support.xmlOne("admin.system.updateRole_1", id));
    }

    @PutMapping("/roles/{id}/menus")
    @RequirePerm("system:role:edit")
    public Result<Map<String, Object>> setRoleMenus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRole(id);
        saveRoleMenus(id, b);
        return Result.ok(support.xmlOne("admin.system.setRoleMenus_1", id));
    }

    @PutMapping("/roles/{id}/status")
    @RequirePerm("system:role:edit")
    public Result<Map<String, Object>> roleStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRole(id);
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null || (status != 0 && status != 1)) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 仅支持 0启用/1禁用");
        }
        support.xmlUpdate("admin.system.roleStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.system.roleStatus_1", id));
    }

    @DeleteMapping("/roles/{id}")
    @RequirePerm("system:role:edit")
    public Result<Void> deleteRole(@PathVariable Long id) {
        requireRole(id);
        Map<String, Object> role = support.xmlOne("admin.system.deleteRole_4", id);
        if ("SUPER_ADMIN".equals(role.get("roleCode"))) {
            throw new BizException(ErrorCode.BAD_REQUEST, "内置角色不可删除");
        }
        if (support.xmlCount("admin.system.deleteRole_3", id) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该角色仍有关联管理员，请先解除");
        }
        support.xmlUpdate("admin.system.deleteRole_2", id);
        support.xmlUpdate("admin.system.deleteRole_1", id);
        return Result.ok();
    }

    private void requireRole(Long id) {
        if (support.xmlOne("admin.system.requireRole_1", id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "角色不存在");
        }
    }

    private void saveRoleMenus(Long roleId, Map<String, Object> b) {
        Object raw = b.get("menuIds");
        if (raw == null) {
            return;
        }
        support.xmlUpdate("admin.system.saveRoleMenus_2", roleId);
        for (Long mid : toLongList(raw)) {
            support.xmlUpdate("admin.system.saveRoleMenus_1", roleId, mid);
        }
    }

    // ------------------------------------------------------------------ 菜单

    @GetMapping("/menus/tree")
    @RequirePerm("system:menu:list")
    public Result<List<Map<String, Object>>> menuTree() {
        List<Map<String, Object>> flat = support.xmlList("admin.system.menuTree_1");
        return Result.ok(AdminSupport.tree(flat, "id", "parentId", "children"));
    }

    @PostMapping("/menus")
    @RequirePerm("system:menu:edit")
    public Result<Map<String, Object>> createMenu(@RequestBody Map<String, Object> b) {
        String name = AdminSupport.require(b, "name", "菜单名称");
        Long id = support.xmlInsert("admin.system.createMenu_2", AdminSupport.longVal(b.get("parentId")) == null ? 0L : AdminSupport.longVal(b.get("parentId")), AdminSupport.intVal(b, "menuType", 2), name, AdminSupport.str(b, "path"), AdminSupport.str(b, "component"), AdminSupport.str(b, "perms"), AdminSupport.strOr(b, "icon", ""), AdminSupport.intVal(b, "sort", 0), AdminSupport.intVal(b, "visible", 0), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.system.createMenu_1", id));
    }

    @PutMapping("/menus/{id}")
    @RequirePerm("system:menu:edit")
    public Result<Map<String, Object>> updateMenu(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireMenu(id);
        support.xmlUpdate("admin.system.updateMenu_2", AdminSupport.longVal(b.get("parentId")), AdminSupport.intVal(b, "menuType"), AdminSupport.str(b, "name"), b.containsKey("path") ? AdminSupport.strOr(b, "path", null) : null, b.containsKey("component") ? AdminSupport.strOr(b, "component", null) : null, b.containsKey("perms") ? AdminSupport.strOr(b, "perms", null) : null, AdminSupport.str(b, "icon"), AdminSupport.intVal(b, "sort"), AdminSupport.intVal(b, "visible"), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.system.updateMenu_1", id));
    }

    @DeleteMapping("/menus/{id}")
    @RequirePerm("system:menu:edit")
    public Result<Void> deleteMenu(@PathVariable Long id) {
        requireMenu(id);
        if (support.xmlCount("admin.system.deleteMenu_3", id) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "存在子菜单，无法删除");
        }
        support.xmlUpdate("admin.system.deleteMenu_2", id);
        support.xmlUpdate("admin.system.deleteMenu_1", id);
        return Result.ok();
    }

    private void requireMenu(Long id) {
        if (support.xmlOne("admin.system.requireMenu_1", id) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "菜单不存在");
        }
    }

    // ------------------------------------------------------------------ 字典

    @GetMapping("/dict-types")
    @RequirePerm("system:dict:list")
    public Result<Map<String, Object>> dictTypes(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        return Result.ok(support.pageXml("admin.system.dictTypes_count", "admin.system.dictTypes_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/dict-types")
    @RequirePerm("system:dict:edit")
    public Result<Map<String, Object>> createDictType(@RequestBody Map<String, Object> b) {
        String type = AdminSupport.require(b, "dictType", "字典类型");
        if (support.xmlCount("admin.system.createDictType_3", type) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "字典类型已存在");
        }
        Long id = support.xmlInsert("admin.system.createDictType_2", type, AdminSupport.require(b, "dictName", "字典名称"), AdminSupport.intVal(b, "status", 0), AdminSupport.strOr(b, "remark", ""));
        return Result.ok(support.xmlOne("admin.system.createDictType_1", id));
    }

    @PutMapping("/dict-types/{id}")
    @RequirePerm("system:dict:edit")
    public Result<Map<String, Object>> updateDictType(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.system.requireDictType", id, "字典类型不存在");
        support.xmlUpdate("admin.system.updateDictType_2", AdminSupport.str(b, "dictName"), AdminSupport.intVal(b, "status"), AdminSupport.str(b, "remark"), id);
        return Result.ok(support.xmlOne("admin.system.updateDictType_1", id));
    }

    @DeleteMapping("/dict-types/{id}")
    @RequirePerm("system:dict:edit")
    public Result<Void> deleteDictType(@PathVariable Long id) {
        Map<String, Object> row = support.xmlOne("admin.system.deleteDictType_3", id);
        if (row == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "字典类型不存在");
        }
        support.xmlUpdate("admin.system.deleteDictType_2", row.get("dictType"));
        support.xmlUpdate("admin.system.deleteDictType_1", id);
        return Result.ok();
    }

    @GetMapping("/dict-items")
    @RequirePerm("system:dict:list")
    public Result<Map<String, Object>> dictItems(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("dictType", AdminSupport.str(q, "dictType"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        return Result.ok(support.pageXml("admin.system.dictItems_count", "admin.system.dictItems_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/dict-items")
    @RequirePerm("system:dict:edit")
    public Result<Map<String, Object>> createDictItem(@RequestBody Map<String, Object> b) {
        String type = AdminSupport.require(b, "dictType", "字典类型");
        String value = AdminSupport.require(b, "dictValue", "字典值");
        if (support.xmlCount("admin.system.createDictItem_3", type, value) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该字典项已存在");
        }
        Long id = support.xmlInsert("admin.system.createDictItem_2", type, value, AdminSupport.require(b, "dictLabel", "字典标签"), AdminSupport.intVal(b, "sort", 0), b.get("extra") == null ? "{}" : AdminSupport.toJson(b.get("extra")), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.system.createDictItem_1", id));
    }

    @PutMapping("/dict-items/{id}")
    @RequirePerm("system:dict:edit")
    public Result<Map<String, Object>> updateDictItem(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.system.requireDictItem", id, "字典项不存在");
        support.xmlUpdate("admin.system.updateDictItem_2", AdminSupport.str(b, "dictLabel"), AdminSupport.intVal(b, "sort"), b.get("extra") == null ? null : AdminSupport.toJson(b.get("extra")), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.system.updateDictItem_1", id));
    }

    @DeleteMapping("/dict-items/{id}")
    @RequirePerm("system:dict:edit")
    public Result<Void> deleteDictItem(@PathVariable Long id) {
        requireRow("admin.system.requireDictItem", id, "字典项不存在");
        support.xmlUpdate("admin.system.deleteDictItem_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 地区

    @GetMapping("/regions")
    @RequirePerm("system:region:list")
    public Result<Object> regions(@RequestParam Map<String, Object> q) {
        String parent = AdminSupport.str(q, "parentCode");
        boolean tree = parent == null;
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("parentCode", parent);
        params.put("level", AdminSupport.intVal(q, "level"));
        params.put("keyword", AdminSupport.str(q, "keyword"));
        List<Map<String, Object>> rows = support.xmlList("admin.system.regions_dynamic", params);
        if (tree) {
            return Result.ok(AdminSupport.tree(rows, "code", "parentCode", "children"));
        }
        return Result.ok(rows);
    }

    @PostMapping("/regions")
    @RequirePerm("system:region:edit")
    public Result<Map<String, Object>> createRegion(@RequestBody Map<String, Object> b) {
        String code = AdminSupport.require(b, "code", "区划代码");
        if (support.xmlCount("admin.system.createRegion_3", code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "区划代码已存在");
        }
        support.xmlUpdate("admin.system.createRegion_2", code, AdminSupport.strOr(b, "parentCode", "0"), AdminSupport.require(b, "name", "名称"), AdminSupport.intVal(b, "level", 3), AdminSupport.str(b, "pinyin"), AdminSupport.intVal(b, "hot", 0), AdminSupport.intVal(b, "status", 0));
        return Result.ok(support.xmlOne("admin.system.createRegion_1", code));
    }

    @PutMapping("/regions/{code}")
    @RequirePerm("system:region:edit")
    public Result<Map<String, Object>> updateRegion(@PathVariable String code, @RequestBody Map<String, Object> b) {
        if (support.xmlCount("admin.system.updateRegion_3", code) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "地区不存在");
        }
        support.xmlUpdate("admin.system.updateRegion_2", AdminSupport.str(b, "name"), AdminSupport.str(b, "pinyin"), AdminSupport.intVal(b, "hot"), AdminSupport.intVal(b, "status"), AdminSupport.str(b, "parentCode"), code);
        return Result.ok(support.xmlOne("admin.system.updateRegion_1", code));
    }

    @PutMapping("/regions/hot")
    @RequirePerm("system:region:edit")
    public Result<Map<String, Object>> regionHot(@RequestBody Map<String, Object> b) {
        if (b.get("codes") != null) {
            List<Long> ignored = new ArrayList<>();
            List<String> codes = toStrList(b.get("codes"));
            support.xmlUpdate("admin.system.regionHot_3");
            for (String c : codes) {
                support.xmlUpdate("admin.system.regionHot_2", c);
            }
            return Result.ok(oneOf("updated", codes.size()));
        }
        String code = AdminSupport.require(b, "code", "区划代码");
        Integer hot = AdminSupport.intVal(b, "hot", 1);
        support.xmlUpdate("admin.system.regionHot_1", hot, code);
        return Result.ok(oneOf("updated", 1));
    }

    @DeleteMapping("/regions/{code}")
    @RequirePerm("system:region:edit")
    public Result<Void> deleteRegion(@PathVariable String code) {
        if (support.xmlCount("admin.system.deleteRegion_2", code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "存在下级地区，无法删除");
        }
        int n = support.xmlUpdate("admin.system.deleteRegion_1", code);
        if (n == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, "地区不存在");
        }
        return Result.ok();
    }

    // ------------------------------------------------------------------ 参数配置

    @GetMapping("/configs")
    @RequirePerm("system:config:list")
    public Result<Map<String, Object>> configs(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("keyword", AdminSupport.str(q, "keyword"));
        Map<String, Object> page = support.pageXml("admin.system.configs_count", "admin.system.configs_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize"));
        List<Map<String, Object>> list = castList(page.get("list"));
        for (Map<String, Object> m : list) {
            maskConfig(m);
        }
        page.put("list", list);
        return Result.ok(page);
    }

    @GetMapping("/configs/{key}")
    @RequirePerm("system:config:list")
    public Result<Map<String, Object>> config(@PathVariable String key) {
        Map<String, Object> row = support.xmlOne("admin.system.config_1", key);
        if (row == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "参数不存在");
        }
        maskConfig(row);
        return Result.ok(row);
    }

    @PutMapping("/configs/{key}")
    @RequirePerm("system:config:edit")
    public Result<Map<String, Object>> updateConfig(@PathVariable String key, @RequestBody Map<String, Object> b) {
        String value = AdminSupport.require(b, "configValue", "参数值");
        int n = support.xmlUpdate("admin.system.updateConfig_3", value, AdminSupport.str(b, "remark"), com.bossai.common.web.UserContext.getUserId(), key);
        if (n == 0) {
            support.xmlUpdate("admin.system.updateConfig_2", key, value, AdminSupport.strOr(b, "configName", key), AdminSupport.strOr(b, "remark", ""), com.bossai.common.web.UserContext.getUserId());
        }
        Map<String, Object> row = support.xmlOne("admin.system.updateConfig_1", key);
        maskConfig(row);
        return Result.ok(row);
    }

    private void maskConfig(Map<String, Object> m) {
        String key = m.get("configKey") == null ? "" : String.valueOf(m.get("configKey"));
        if (key.toLowerCase().matches(".*(secret|password|token|private).*")) {
            m.put("configValue", "******");
        }
    }

    // ------------------------------------------------------------------ 消息模板

    @GetMapping("/message-templates")
    @RequirePerm("system:template:list")
    public Result<Map<String, Object>> templates(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("code", AdminSupport.str(q, "code"));
        params.put("channel", AdminSupport.intVal(q, "channel"));
        params.put("status", AdminSupport.intVal(q, "status"));
        return Result.ok(support.pageXml("admin.system.templates_count", "admin.system.templates_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/message-templates")
    @RequirePerm("system:template:edit")
    public Result<Map<String, Object>> createTemplate(@RequestBody Map<String, Object> b) {
        String code = AdminSupport.require(b, "code", "模板编码");
        if (support.xmlCount("admin.system.createTemplate_3", code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "模板编码已存在");
        }
        Long id = support.xmlInsert("admin.system.createTemplate_2", code, AdminSupport.intVal(b, "channel", 1), AdminSupport.str(b, "titleTpl"), AdminSupport.require(b, "contentTpl", "内容模板"), AdminSupport.str(b, "thirdTplId"), AdminSupport.intVal(b, "status", 0), AdminSupport.strOr(b, "remark", ""));
        return Result.ok(support.xmlOne("admin.system.createTemplate_1", id));
    }

    @PutMapping("/message-templates/{id}")
    @RequirePerm("system:template:edit")
    public Result<Map<String, Object>> updateTemplate(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.system.requireTemplate", id, "模板不存在");
        support.xmlUpdate("admin.system.updateTemplate_2", AdminSupport.str(b, "titleTpl"), AdminSupport.str(b, "contentTpl"), AdminSupport.str(b, "thirdTplId"), AdminSupport.intVal(b, "status"), AdminSupport.str(b, "remark"), AdminSupport.intVal(b, "channel"), id);
        return Result.ok(support.xmlOne("admin.system.updateTemplate_1", id));
    }

    @DeleteMapping("/message-templates/{id}")
    @RequirePerm("system:template:edit")
    public Result<Void> deleteTemplate(@PathVariable Long id) {
        requireRow("admin.system.requireTemplate", id, "模板不存在");
        support.xmlUpdate("admin.system.deleteTemplate_1", id);
        return Result.ok();
    }

    @PutMapping("/message-templates/{id}/status")
    @RequirePerm("system:template:edit")
    public Result<Map<String, Object>> templateStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.system.requireTemplate", id, "模板不存在");
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 不能为空");
        }
        support.xmlUpdate("admin.system.templateStatus_2", status, id);
        return Result.ok(support.xmlOne("admin.system.templateStatus_1", id));
    }

    @PostMapping("/message-templates/{id}/test")
    @RequirePerm("system:template:edit")
    public Result<Map<String, Object>> testTemplate(@PathVariable Long id, @RequestBody(required = false) Map<String, Object> b) {
        Map<String, Object> tpl = support.xmlOne("admin.system.testTemplate_1", id);
        if (tpl == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "模板不存在");
        }
        String phone = b == null ? null : AdminSupport.str(b, "phone");
        Map<String, Object> req = new LinkedHashMap<>();
        req.put("templateCode", tpl.get("code"));
        Map<String, Object> vars = b != null && b.get("variables") instanceof Map ? castMap(b.get("variables")) : new LinkedHashMap<>();
        req.put("variables", vars);
        if (StringUtils.hasText(phone)) {
            req.put("phone", phone);
            Object data = remoteClient.notificationPost("/internal/v1/sms/send", req);
            return Result.ok(data instanceof Map ? castMap(data) : oneOf("sent", true));
        }
        Long userId = b == null || b.get("userId") == null ? 1L : AdminSupport.longVal(b.get("userId"));
        req.put("userId", userId);
        req.put("userRole", b == null ? 1 : AdminSupport.intVal(b, "userRole", 1));
        Integer channel = AdminSupport.intVal(tpl, "channel", 1);
        req.put("channels", java.util.Collections.singletonList(channel == 3 ? 3 : channel));
        Object data = remoteClient.notificationPost("/internal/v1/notifications/send", req);
        return Result.ok(data instanceof Map ? castMap(data) : oneOf("sent", true));
    }

    // ------------------------------------------------------------------ App 版本

    @GetMapping("/app-versions")
    @RequirePerm("system:version:list")
    public Result<Map<String, Object>> appVersions(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("platform", AdminSupport.str(q, "platform"));
        params.put("status", AdminSupport.intVal(q, "status"));
        return Result.ok(support.pageXml("admin.system.appVersions_count", "admin.system.appVersions_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @PostMapping("/app-versions")
    @RequirePerm("system:version:edit")
    public Result<Map<String, Object>> createVersion(@RequestBody Map<String, Object> b) {
        String platform = AdminSupport.require(b, "platform", "平台");
        Integer code = AdminSupport.intVal(b, "versionCode");
        if (code == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "versionCode 不能为空");
        }
        if (support.xmlCount("admin.system.createVersion_3", platform, code) > 0) {
            throw new BizException(ErrorCode.BAD_REQUEST, "该平台版本号已存在");
        }
        Long id = support.xmlInsert("admin.system.createVersion_2", platform, AdminSupport.require(b, "versionName", "版本名"), code, AdminSupport.strOr(b, "downloadUrl", ""), AdminSupport.intVal(b, "forceUpdate", 0), AdminSupport.strOr(b, "releaseNote", ""), AdminSupport.intVal(b, "status", 0), AdminSupport.intVal(b, "status", 0) == 0 ? java.sql.Timestamp.valueOf(java.time.LocalDateTime.now()) : null);
        return Result.ok(support.xmlOne("admin.system.createVersion_1", id));
    }

    @PutMapping("/app-versions/{id}")
    @RequirePerm("system:version:edit")
    public Result<Map<String, Object>> updateVersion(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.system.requireAppVersion", id, "版本不存在");
        support.xmlUpdate("admin.system.updateVersion_2", AdminSupport.str(b, "versionName"), AdminSupport.intVal(b, "versionCode"), AdminSupport.str(b, "downloadUrl"), AdminSupport.intVal(b, "forceUpdate"), AdminSupport.str(b, "releaseNote"), AdminSupport.intVal(b, "status"), id);
        return Result.ok(support.xmlOne("admin.system.updateVersion_1", id));
    }

    @PutMapping("/app-versions/{id}/status")
    @RequirePerm("system:version:edit")
    public Result<Map<String, Object>> versionStatus(@PathVariable Long id, @RequestBody Map<String, Object> b) {
        requireRow("admin.system.requireAppVersion", id, "版本不存在");
        Integer status = AdminSupport.intVal(b, "status");
        if (status == null) {
            throw new BizException(ErrorCode.BAD_REQUEST, "status 不能为空");
        }
        support.xmlUpdate("admin.system.versionStatus_2", status, status, id);
        return Result.ok(support.xmlOne("admin.system.versionStatus_1", id));
    }

    @DeleteMapping("/app-versions/{id}")
    @RequirePerm("system:version:edit")
    public Result<Void> deleteVersion(@PathVariable Long id) {
        requireRow("admin.system.requireAppVersion", id, "版本不存在");
        support.xmlUpdate("admin.system.deleteVersion_1", id);
        return Result.ok();
    }

    // ------------------------------------------------------------------ 日志

    @GetMapping("/operation-logs")
    @RequirePerm("system:oplog:list")
    public Result<Map<String, Object>> operationLogs(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("adminName", AdminSupport.str(q, "adminName"));
        params.put("module", AdminSupport.str(q, "module"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.system.operationLogs_count", "admin.system.operationLogs_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    @GetMapping("/login-logs")
    @RequirePerm("system:loginlog:list")
    public Result<Map<String, Object>> loginLogs(@RequestParam Map<String, Object> q) {
        Map<String, Object> params = new LinkedHashMap<>();
        params.put("username", AdminSupport.str(q, "username"));
        params.put("status", AdminSupport.intVal(q, "status"));
        params.put("startDate", AdminSupport.str(q, "startDate"));
        params.put("endDate", AdminSupport.str(q, "endDate"));
        return Result.ok(support.pageXml("admin.system.loginLogs_count", "admin.system.loginLogs_list", params,
                AdminSupport.intVal(q, "pageNum"), AdminSupport.intVal(q, "pageSize")));
    }

    // ------------------------------------------------------------------ 工具

    private Map<String, Object> oneOf(String key, Object value) {
        Map<String, Object> m = new LinkedHashMap<>();
        m.put(key, value);
        return m;
    }

    private void requireRow(String countStatement, Long id, String msg) {
        if (support.xmlCount(countStatement, id) == 0) {
            throw new BizException(ErrorCode.NOT_FOUND, msg);
        }
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> castMap(Object o) {
        return (Map<String, Object>) o;
    }

    @SuppressWarnings("unchecked")
    private static List<Map<String, Object>> castList(Object o) {
        return o instanceof List ? (List<Map<String, Object>>) o : new ArrayList<>();
    }

    private static List<Long> toLongList(Object raw) {
        List<Long> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                Long v = AdminSupport.longVal(o);
                if (v != null) {
                    out.add(v);
                }
            }
        } else if (raw instanceof String) {
            for (String s : ((String) raw).split(",")) {
                Long v = AdminSupport.longVal(s);
                if (v != null) {
                    out.add(v);
                }
            }
        }
        return out;
    }

    private static List<String> toStrList(Object raw) {
        List<String> out = new ArrayList<>();
        if (raw instanceof List) {
            for (Object o : (List<?>) raw) {
                if (o != null) {
                    out.add(String.valueOf(o));
                }
            }
        } else if (raw instanceof String) {
            out.addAll(Arrays.asList(((String) raw).split(",")));
        }
        return out;
    }
}
