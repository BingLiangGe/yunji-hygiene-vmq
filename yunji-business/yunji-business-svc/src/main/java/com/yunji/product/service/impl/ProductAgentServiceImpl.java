package com.yunji.product.service.impl;

import cn.hutool.core.lang.Assert;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.yunji.common.model.cache.ProductAgentCacheDTO;
import com.yunji.common.utils.bean.BeanUtils;
import com.yunji.product.bo.ProductAgentListQueryBO;
import com.yunji.product.bo.ProductAgentSelectQueryBO;
import com.yunji.product.bo.ProductAgentUpdateBO;
import com.yunji.product.cache.ProductCache;
import com.yunji.product.convert.ProductAgentConvert;
import com.yunji.product.dao.IProductAgentDao;
import com.yunji.product.dao.IProductDao;
import com.yunji.product.domain.ProductAgentDO;
import com.yunji.product.dto.ProductAgentPriceDTO;
import com.yunji.product.service.IProductAgentService;
import org.springframework.stereotype.Service;

import javax.annotation.Resource;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;


/**
 * @Project yunji-hygiene
 * @Package com.yunji.product.service.impl
 * @FileName ProductAgentServiceImpl.java
 * @Copyright Copyright © 2024 云集互联. All Rights Reserved
 * @Company com
 * @Version 1.0
 * @Since JDK1.8.0_201
 * @CreateTime 2024-04-01 23:38:08
 * @Description 商品授权代理接口实现
 * @Modification History
 * Author					History Time			Version			Description
 * -------------------------------------------------------------------------------
 * HuaAo				2024-04-01 23:38:08		1.0				1.0
 */
@Service
public class ProductAgentServiceImpl implements IProductAgentService {

    @Resource
    private IProductAgentDao productAgentDao;

    @Resource
    private IProductDao productDao;

    /**
     * @param agent 代理商品绑定关系
     * @Title create
     * @Desc 创建代理商品绑定关系
     * @Date 2024-06-11 16:55:40.593
     * @Return boolean 创建结果
     */
    public boolean create(ProductAgentDO agent) {
        return productAgentDao.save(agent);
    }

    /**
     * @param agent 代理商品绑定关系
     * @Title update
     * @Desc 更新代理商品绑定关系
     * @Date 2024-06-11 17:43:49.704
     * @Return boolean 更新结果
     */
    @Override
    public boolean update(ProductAgentDO agent) {
        return productAgentDao.updateById(agent);
    }

    @Override
    public boolean updateByBO(ProductAgentUpdateBO bo) {
        return productAgentDao.updateByBo(bo);
    }

    /**
     * @Title select
     * @Desc 获取当前代理商品信息详情
     * @Date 2024-06-11 17:59:59.891
     * @Return ProductAgent 商品信息详情
     */
    @Override
    public ProductAgentDO select(ProductAgentSelectQueryBO bo) {
        return productAgentDao.select(bo);
    }

    /**
     * @Title search
     * @Desc 查询商品代理信息列表
     * @Date 2024-06-11 18:01:54.802
     * @Return List<ProductAgent> 商品代理信息列表
     */
    @Override
    public List<ProductAgentDO> search(ProductAgentListQueryBO bo) {
        return productAgentDao.search(bo);
    }

    /**
     * @Title search
     * @Desc 查询商品代理信息列表
     * @Date 2024-06-11 18:01:54.802
     * @Return List<ProductAgent> 商品代理信息列表
     */
    @Override
    public List<ProductAgentPriceDTO> searchDTO(ProductAgentListQueryBO bo) {
        List<ProductAgentDO> productAgentList = productAgentDao.search(bo);
        return ProductAgentConvert.domainToDTO(productAgentList, productDao);
    }


    @Override
    public List<Long> selectAgentIdByProductId(Long... ids) {
        List<String> productIds = productAgentDao.selectAgentIdByProductId(ids);
        return productIds.stream().mapToLong((t -> Long.valueOf(t))).boxed().collect(Collectors.toList());
    }

    @Override
    public boolean deleteByManagerIds(Long... managerIds) {
        return productAgentDao.deleteByManagerIds(managerIds);
    }

    @Override
    public boolean deleteByProductId(Long[] ids) {
        return productAgentDao.deleteByProductIds(ids);
    }

    @Override
    public ProductAgentCacheDTO getCacheByBelong(Long belongId, Long productId) {
        ProductAgentDO domain = productAgentDao.getCacheByBelong(belongId, productId);
        if (domain != null) {
            ProductAgentCacheDTO cache = new ProductAgentCacheDTO();
            BeanUtils.clone(domain, cache);
            return cache;
        }
        return null;
    }

    @Override
    public List<ProductAgentCacheDTO> getCacheByBelong(Long belongId, List<Long> productIds) {
        List<ProductAgentDO> list = productAgentDao.getCacheByBelong(belongId, productIds);
        if (list != null) {
            List<ProductAgentCacheDTO> dtoList = new ArrayList<>();
            for (ProductAgentDO domain : list) {
                ProductAgentCacheDTO cache = new ProductAgentCacheDTO();
                BeanUtils.clone(domain, cache);
                cache.setProductName(ProductCache.getProductName(domain.getProductId()));
                dtoList.add(cache);
            }
            return dtoList;
        }
        return Collections.emptyList();
    }


    public Map<Long, ProductAgentDO> selectEnabledAuthMap(Long siteId,
                                                          Long belongId, Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        LambdaQueryWrapper<ProductAgentDO> qw = new LambdaQueryWrapper<ProductAgentDO>()
                .eq(ProductAgentDO::getDelFlag, 0)
                .eq(ProductAgentDO::getStatus, 0)          // 0=开启
                .in(ProductAgentDO::getProductId, productIds)
                .and(w -> {
                    // 兼容：有的记录只填 belong_id，有的只填 site_id
                    boolean hasBelong = (belongId != null);
                    if (hasBelong) {
                        w.eq(ProductAgentDO::getBelongId, belongId).or()
                                .eq(ProductAgentDO::getSiteId, siteId);
                    } else {
                        w.eq(ProductAgentDO::getSiteId, siteId);
                    }
                });

        List<ProductAgentDO> rows = productAgentDao.list(qw);

        // product_id -> ProductAgentDO（重复取第一条即可）
        return rows.stream().collect(Collectors.toMap(
                ProductAgentDO::getProductId,
                Function.identity(),
                (a, b) -> a
        ));
    }

    @Override
    public Map<Long, ProductAgentDO> selectEnabledAuthMap(Long siteId,
                                                          Long agentId,
                                                          Long belongId,
                                                          Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyMap();
        }
        Assert.notNull(siteId, "siteId不能为空（目标网点必须存在）");

        LambdaQueryWrapper<ProductAgentDO> qw = new LambdaQueryWrapper<ProductAgentDO>()
                .eq(ProductAgentDO::getDelFlag, 0)
                .eq(ProductAgentDO::getStatus, 0) // 0=开启 才算有权限
                .in(ProductAgentDO::getProductId, productIds)
                .and(w -> {
                    // 目标网点维度
                    w.eq(ProductAgentDO::getSiteId, siteId);

                    // 目标代理维度（你们截图就是“指定代理商”）
                    if (agentId != null) {
                        w.or().eq(ProductAgentDO::getAgentId, agentId);
                    }

                    // 目标归属维度（有些历史数据只填 belong_id）
                    if (belongId != null) {
                        w.or().eq(ProductAgentDO::getBelongId, belongId);
                    }
                });

        List<ProductAgentDO> rows = productAgentDao.list(qw);
        return rows.stream().collect(Collectors.toMap(
                ProductAgentDO::getProductId,
                Function.identity(),
                (a, b) -> a // 重复取第一条
        ));
    }

    @Override
    public List<ProductAgentDO> listAuthRows(Long siteId,
                                             Long agentId,
                                             Long belongId,
                                             Collection<Long> productIds) {
        if (productIds == null || productIds.isEmpty()) {
            return Collections.emptyList();
        }
        Assert.notNull(siteId, "目标siteId不能为空");

        LambdaQueryWrapper<ProductAgentDO> qw = new LambdaQueryWrapper<ProductAgentDO>()
                .eq(ProductAgentDO::getDelFlag, 0)
                .in(ProductAgentDO::getProductId, productIds)
                .and(w -> {
                    boolean has = false;

                    // site
                    w.eq(ProductAgentDO::getSiteId, siteId);
                    has = true;

                    // agent
                    if (agentId != null) {
                        w.or().eq(ProductAgentDO::getAgentId, agentId);
                    }

                    // belong
                    if (belongId != null) {
                        w.or().eq(ProductAgentDO::getBelongId, belongId);
                    }
                });

        return productAgentDao.list(qw);
    }

    @Override
    public Map<Long, Integer> calcAccreditStatusMap(Long siteId,
                                                    Long agentId,
                                                    Long belongId,
                                                    Collection<Long> productIds) {

        List<ProductAgentDO> rows = listAuthRows(siteId, agentId, belongId, productIds);

        // 分组：productId -> 多条授权记录
        Map<Long, List<ProductAgentDO>> group = rows.stream()
                .collect(Collectors.groupingBy(ProductAgentDO::getProductId));

        Map<Long, Integer> result = new HashMap<>(productIds.size());

        for (Long pid : productIds) {
            List<ProductAgentDO> list = group.get(pid);

            // 默认无记录 => 无权限
            int status = 1;

            if (list != null && !list.isEmpty()) {

                // 1) site 优先
                Optional<ProductAgentDO> siteRow = list.stream()
                        .filter(r -> r.getSiteId() != null && r.getSiteId().equals(siteId))
                        .findFirst();
                if (siteRow.isPresent()) {
                    status = normalizeStatus(siteRow.get().getStatus());
                } else {

                    // 2) agent 次之
                    if (agentId != null) {
                        Optional<ProductAgentDO> agentRow = list.stream()
                                .filter(r -> r.getAgentId() != null && r.getAgentId().equals(agentId))
                                .findFirst();
                        if (agentRow.isPresent()) {
                            status = normalizeStatus(agentRow.get().getStatus());
                        } else {

                            // 3) belong 再次
                            if (belongId != null) {
                                Optional<ProductAgentDO> belongRow = list.stream()
                                        .filter(r -> r.getBelongId() != null && r.getBelongId().equals(belongId))
                                        .findFirst();
                                if (belongRow.isPresent()) {
                                    status = normalizeStatus(belongRow.get().getStatus());
                                }
                            }
                        }
                    } else {
                        // agentId为空时直接走 belong
                        if (belongId != null) {
                            Optional<ProductAgentDO> belongRow = list.stream()
                                    .filter(r -> r.getBelongId() != null && r.getBelongId().equals(belongId))
                                    .findFirst();
                            if (belongRow.isPresent()) {
                                status = normalizeStatus(belongRow.get().getStatus());
                            }
                        }
                    }
                }
            }
            result.put(pid, status);
        }

        return result;
    }

    /**
     * 统一status语义：0=开启(√)，其他都按停用(X)
     */
    private int normalizeStatus(Integer dbStatus) {
        return (dbStatus != null && dbStatus == 0) ? 0 : 1;
    }


}
