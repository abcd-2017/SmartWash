package com.smartwash.vo.mobile_admin;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

/**
 * 移动端管理小工具元信息：当前用户可用的工具清单（由后端权限过滤）。
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
public class MobileAdminMetaVo {

    /** 可用工具列表（仅含当前用户已授权的工具） */
    private List<Tool> tools;

    @Data
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Tool {

        /** 工具标识（权限 code，如 captcha:view） */
        private String code;

        /** 工具名称 */
        private String description;

        /** 是否需二次验证（step-up）后才可使用 */
        private boolean stepUpRequired;
    }
}
