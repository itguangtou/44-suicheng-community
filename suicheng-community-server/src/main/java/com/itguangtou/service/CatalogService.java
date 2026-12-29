package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.CatalogQueryMapper;
import com.itguangtou.mapper.ShopApplicationMapper;
import com.itguangtou.mapper.ShopProductMapper;
import com.itguangtou.mapper.StockEventMapper;
import com.itguangtou.pojo.entity.ShopApplication;
import com.itguangtou.pojo.entity.ShopProduct;
import com.itguangtou.pojo.entity.StockEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;
import java.time.LocalDateTime;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private final org.springframework.core.env.Environment environment;
    private final ShopApplicationMapper shopApplicationMapper;
    private final ShopProductMapper shopProductMapper;
    private final StockEventMapper stockEventMapper;
    private final CatalogQueryMapper queries;

    public record Product(String id,String merchantId,String shop,String name,String cat,String desc,long price,
                          String spec,String unit,int stock,int sales,String cover,String status,String reason) {}

    public List<Product> products(long community, Long shopId, boolean published) {
        return queries.products(community, shopId, published, ShopCollectionService.simulation(environment)).stream().map(r -> new Product(r.getId(),r.getShopId(),r.getShop(),r.getName(),
                r.getCategory(),r.getDescription(),r.getPrice().longValue(),r.getSpec(),
                r.getUnit(),r.getStock(),r.getSales(),r.getCover(),r.getStatus(),
                published ? "" : r.getReason())).toList();
    }

    private long shop(long community,long owner,long shopId) {
        return shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId).eq(ShopApplication::getCommunityId, community)
                .eq(ShopApplication::getId, shopId).eq(ShopApplication::getUserId, owner).eq(ShopApplication::getStatus, "approved")
                .last("FOR UPDATE")).stream().map(ShopApplication::getId).findFirst().orElseThrow(()->new BusinessException("尚未通过入驻审核"));
    }

    @Transactional
    public void save(long community,long user,long shopId,Product p) {
        long shop = shop(community,user,shopId);
        // 兼容旧版小程序的预设封面，库中只保存相对接口路径。
        String cover = p.cover == null ? "" : p.cover.replaceFirst("^/assets/images/goods_", "/api/uploads/goods/goods_");
        if (p.name==null || p.name.isBlank() || p.name.length()>80 || p.stock<0 || p.price<1 || p.price>100000000 ||
            p.unit==null || p.unit.isBlank() || p.unit.length()>16 || p.spec==null || p.spec.length()>60 ||
            p.desc==null || p.desc.length()>500 || p.cat==null || !Set.of("熟食热菜","生鲜蔬果","时令水果","粮油调味","日用百货").contains(p.cat) ||
            !cover.matches("(/api/uploads/goods/goods_[a-z_]+[.]jpg|/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](png|jpg|jpeg|webp))"))
            throw new BusinessException("请检查商品名称、图片、分类、价格和库存");
        long id;
        int prev=0;
        if (p.id==null || p.id.isBlank()) {
            var product = new ShopProduct().setSubmittedAt(LocalDateTime.now()).setShopId(shop).setName(p.name.strip())
                    .setCategory(p.cat).setDescription(p.desc).setPrice(p.price).setSpec(p.spec)
                    .setUnit(p.unit).setStock(p.stock).setCover(cover);
            shopProductMapper.insert(product);
            id = product.getId();
        } else {
            id=Long.parseLong(p.id);
            prev=shopProductMapper.selectList(Wrappers.<ShopProduct>lambdaQuery().select(ShopProduct::getStock)
                    .eq(ShopProduct::getId, id).eq(ShopProduct::getShopId, shop)
                    .ne(ShopProduct::getStatus, "deleted").last("FOR UPDATE")).stream().map(ShopProduct::getStock).findFirst().orElseThrow(()->new BusinessException("商品不存在"));
            shopProductMapper.update(Wrappers.<ShopProduct>lambdaUpdate()
                    .set(ShopProduct::getName, p.name.strip()).set(ShopProduct::getCategory, p.cat)
                    .set(ShopProduct::getDescription, p.desc).set(ShopProduct::getPrice, p.price)
                    .set(ShopProduct::getSpec, p.spec).set(ShopProduct::getUnit, p.unit)
                    .set(ShopProduct::getStock, p.stock).set(ShopProduct::getCover, cover)
                    .set(ShopProduct::getStatus, "pending").set(ShopProduct::getReviewer, null)
                    .set(ShopProduct::getSubmittedAt, LocalDateTime.now())
                    .set(ShopProduct::getReviewedAt, null).set(ShopProduct::getReason, "")
                    .eq(ShopProduct::getId, id).eq(ShopProduct::getShopId, shop));
        }
        if (prev!=p.stock) stockEventMapper.insert(new StockEvent().setProductId(id).setQtyChange(p.stock-prev)
                .setNote("商家维护"));
    }

    @Transactional
    public void change(long community,long owner,long shopId,long id,String target) {
        long shop=shop(community,owner,shopId);
        var change = Wrappers.<ShopProduct>lambdaUpdate()
                .eq(ShopProduct::getShopId, shop).eq(ShopProduct::getId, id)
                .set(ShopProduct::getStatus, target);
        switch (target) {
            case "on" -> change.eq(ShopProduct::getStatus, "off");
            case "off" -> change.eq(ShopProduct::getStatus, "on");
            case "deleted" -> change.ne(ShopProduct::getStatus, "deleted");
            default -> throw new BusinessException("无效状态");
        }
        if (shopProductMapper.update(change) != 1)
            throw new BusinessException("请刷新后重试，未审核通过不可上架");
    }

    public void review(long community,long staff,long id,boolean approved,String reason) {
        if (!approved && (reason==null || reason.isBlank() || reason.length()>200))
            throw new BusinessException("请填写驳回原因");
        if (queries.reviewProduct(approved?"on":"rejected", approved?"":reason, staff, id, community)!=1)
            throw new BusinessException("商品已处理或不存在");
    }
}
