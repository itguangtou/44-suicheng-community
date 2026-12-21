package com.itguangtou.service;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.support.GeneratedKeyHolder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CatalogService {
    private final JdbcTemplate db;
    public record Product(String id,String merchantId,String shop,String name,String cat,String desc,long price,
                          String spec,String unit,int stock,int sales,String cover,String status,String reason) {}

    public List<Product> products(long community, Long owner, boolean published) {
        return db.query("""
            select p.*,s.shop from tb_product p join tb_shop_application s on s.id=p.shop_id
            where s.community_id=? and s.status='approved' and p.status<>'deleted'
            """+(published ? " and p.status='on'" : "")+(owner==null?"":" and s.user_id=?")+" order by p.id desc",
            (r,i)->new Product(r.getString("id"),r.getString("shop_id"),r.getString("shop"),r.getString("name"),
                r.getString("category"),r.getString("description"),r.getLong("price"),r.getString("spec"),
                r.getString("unit"),r.getInt("stock"),r.getInt("sales"),r.getString("cover"),r.getString("status"),
                published ? "" : r.getString("reason")),
            owner==null ? new Object[]{community} : new Object[]{community,owner});
    }

    private long shop(long community,long owner) {
        return db.queryForList("select id from tb_shop_application where community_id=? and user_id=? and status='approved' for update",
            Long.class,community,owner).stream().findFirst().orElseThrow(()->new BusinessException("尚未通过入驻审核"));
    }

    @Transactional
    public void save(long community,long user,Product p) {
        long shop = shop(community,user);
        if (p.name==null || p.name.isBlank() || p.name.length()>80 || p.stock<0 || p.price<1 || p.price>100000000 ||
            p.unit==null || p.unit.isBlank() || p.unit.length()>16 || p.spec==null || p.spec.length()>60 ||
            p.desc==null || p.desc.length()>500 || p.cat==null || !Set.of("熟食热菜","生鲜蔬果","时令水果","粮油调味","日用百货").contains(p.cat) ||
            p.cover==null || !p.cover.matches("(/assets/images/goods_[a-z_]+[.]jpg|/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](png|jpg|jpeg|webp))"))
            throw new BusinessException("请检查商品名称、图片、分类、价格和库存");
        long id;
        int prev=0;
        if (p.id==null || p.id.isBlank()) {
            var key = new GeneratedKeyHolder();
            db.update(c -> {
                var ps=c.prepareStatement("""
                    insert into tb_product(shop_id,name,category,description,price,spec,unit,stock,cover) values(?,?,?,?,?,?,?,?,?)
                    """,new String[]{"id"});
                ps.setLong(1,shop); ps.setString(2,p.name.strip()); ps.setString(3,p.cat); ps.setString(4,p.desc);
                ps.setLong(5,p.price); ps.setString(6,p.spec); ps.setString(7,p.unit);
                ps.setInt(8,p.stock); ps.setString(9,p.cover);
                return ps;
            },key);
            id=Objects.requireNonNull(key.getKey()).longValue();
        } else {
            id=Long.parseLong(p.id);
            prev=db.queryForList("select stock from tb_product where id=? and shop_id=? and status<>'deleted' for update",
                Integer.class,id,shop).stream().findFirst().orElseThrow(()->new BusinessException("商品不存在"));
            db.update("""
                update tb_product set name=?,category=?,description=?,price=?,spec=?,unit=?,stock=?,cover=?,
                status='pending',reviewer=null,reviewed_at=null,reason='' where id=? and shop_id=?
                """,p.name.strip(),p.cat,p.desc,p.price,p.spec,p.unit,p.stock,p.cover,id,shop);
        }
        if (prev!=p.stock) db.update("insert into tb_stock_event(product_id,qty_change,note) values(?,?,?)",id,p.stock-prev,"商家维护");
    }

    @Transactional
    public void change(long community,long owner,long id,String target) {
        long shop=shop(community,owner);
        String from = switch(target) {
            case "on" -> "status='off'";
            case "off" -> "status='on'";
            case "deleted" -> "status<>'deleted'";
            default -> throw new BusinessException("无效状态");
        };
        if (db.update("update tb_product set status=? where shop_id=? and id=? and "+from,target,shop,id)!=1)
            throw new BusinessException("请刷新后重试，未审核通过不可上架");
    }

    public void review(long community,long staff,long id,boolean approved,String reason) {
        if (!approved && (reason==null || reason.isBlank() || reason.length()>200))
            throw new BusinessException("请填写驳回原因");
        if (db.update("""
            update tb_product set status=?,reason=?,reviewer=?,reviewed_at=current_timestamp where id=? and status='pending'
            and shop_id in (select id from tb_shop_application where community_id=? and status='approved')
            """,approved?"on":"rejected",approved?"":reason,staff,id,community)!=1)
            throw new BusinessException("商品已处理或不存在");
    }
}
