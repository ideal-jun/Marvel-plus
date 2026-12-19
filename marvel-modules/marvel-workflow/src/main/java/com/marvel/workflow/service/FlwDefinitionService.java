package com.marvel.workflow.service;

import com.marvel.common.core.domain.PageResult;
import com.marvel.common.mybatis.core.page.PageQuery;
import com.marvel.workflow.domain.vo.FlowDefinitionVo;
import jakarta.servlet.http.HttpServletResponse;
import org.dromara.warm.flow.orm.entity.FlowDefinition;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Collection;

/** 流程定义服务。 */
public interface FlwDefinitionService {

    /**
     * 查询流程定义列表
     *
     * @param flowDefinition 流程定义信息
     * @param pageQuery      分页
     * @return 返回分页列表
     */
    PageResult<FlowDefinitionVo> queryList(FlowDefinition flowDefinition, PageQuery pageQuery);

    /**
     * 查询未发布的流程定义列表
     *
     * @param flowDefinition 流程定义信息
     * @param pageQuery      分页
     * @return 返回分页列表
     */
    PageResult<FlowDefinitionVo> unPublishList(FlowDefinition flowDefinition, PageQuery pageQuery);

    /**
     * 发布流程定义
     *
     * @param id 流程定义id
     * @return 发布成功返回 {@code true}
     */
    boolean publish(Long id);

    /**
     * 导入流程定义
     *
     * @param file     流程定义 Json 文件
     * @param category 导入后绑定的流程分类
     * @return 导入成功返回 {@code true}
     */
    boolean importJson(MultipartFile file, String category);

    /**
     * 导出流程定义
     *
     * @param id       流程定义id
     * @param response HTTP 响应对象，用于输出定义 Json 内容
     * @throws IOException 异常
     */
    void exportDef(Long id, HttpServletResponse response) throws IOException;

    /**
     * 删除流程定义
     *
     * @param ids 流程定义id
     * @return 删除成功返回 {@code true}
     */
    boolean removeDef(Collection<Long> ids);
}
