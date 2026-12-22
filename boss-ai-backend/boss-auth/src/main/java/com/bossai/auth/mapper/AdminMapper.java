package com.bossai.auth.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.bossai.auth.entity.AdminEntity;
import com.bossai.auth.vo.MenuVO;
import org.apache.ibatis.annotations.Param;

import java.util.List;

public interface AdminMapper extends BaseMapper<AdminEntity> {

    List<String> selectRoleCodes(@Param("adminId") Long adminId);

    List<MenuVO> selectMenusByAdminId(@Param("adminId") Long adminId);

    List<MenuVO> selectAllMenus();
}
