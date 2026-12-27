package com.itguangtou.service;

import java.time.LocalDateTime;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.DeliveryAddressMapper;
import com.itguangtou.mapper.ShopApplicationMapper;
import com.itguangtou.mapper.UserMapper;
import com.itguangtou.pojo.entity.DeliveryAddress;
import com.itguangtou.pojo.entity.ShopApplication;
import com.itguangtou.pojo.entity.User;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.util.List;

@Service
@RequiredArgsConstructor
public class PersonalService {
    private final com.itguangtou.mapper.InboxQueryMapper messages;
    public List<com.itguangtou.mapper.InboxQueryMapper.Message> inbox(long community,long user) {
        return messages.inbox(community,user);
    }
    private final DeliveryAddressMapper deliveryAddressMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final UserMapper userMapper;
    private final com.itguangtou.mapper.ShopProfileMapper profiles;

    public record Profile(String category,String bank,String tail) {}
    @Transactional
    public void profile(long community,long user,Profile p) {
        String category=text(p.category,32);
        String bank=p.bank==null?"":p.bank.strip(), tail=p.tail==null?"":p.tail.strip();
        if ((!bank.isEmpty() || !tail.isEmpty()) && (!bank.matches("[一-龥a-zA-Z（）() ]{2,40}") || !tail.matches("[0-9]{4}")))
            throw new BusinessException("请填写银行名称和四位尾号");
        var shop=shopApplicationMapper.selectOne(Wrappers.<ShopApplication>lambdaQuery()
            .eq(ShopApplication::getUserId,user).eq(ShopApplication::getCommunityId,community).last("FOR UPDATE"));
        if(shop==null) throw new BusinessException("请先提交入驻申请");
        var data=new com.itguangtou.pojo.entity.ShopProfile().setShopId(shop.getId()).setCategory(category).setBank(bank).setTail(tail);
        if(profiles.selectById(shop.getId())==null) profiles.insert(data);
        else profiles.updateById(data);
    }

    public record Address(Long id, String recipient, String phone, String detail, String tag, boolean primary) {}
    public record Application(Long id, String shop, String contact, String phone, String location,
                              String license, boolean agreed, String status, String reason,
                              String category, String bank, String tail) {
        public Application(Long id,String shop,String contact,String phone,String location,String license,
                           boolean agreed,String status,String reason) {
            this(id,shop,contact,phone,location,license,agreed,status,reason,null,null,null);
        }
    }

    private void lockUser(long user) {
        if (userMapper.selectList(Wrappers.<User>lambdaQuery().select(User::getId)
                .eq(User::getId, user).last("FOR UPDATE")).isEmpty())
            throw new BusinessException("用户不存在");
    }

    private static String text(String value, int max) {
        if (value == null || value.isBlank() || value.strip().length() > max)
            throw new BusinessException("请检查必填信息和长度");
        return value.strip();
    }

    private static String phone(String value) {
        if (value == null || !value.matches("1[3-9][0-9]{9}")) throw new BusinessException("请填写有效手机号");
        return value;
    }

    public List<Address> addresses(long user) {
        return deliveryAddressMapper.selectList(Wrappers.<DeliveryAddress>lambdaQuery()
                .eq(DeliveryAddress::getUserId, user).orderByDesc(DeliveryAddress::getPreferred)
                .orderByDesc(DeliveryAddress::getId)).stream().map(rs -> new Address(rs.getId().longValue(), rs.getRecipient(), rs.getPhone(),
                rs.getDetail(), rs.getTag(), Integer.valueOf(1).equals(rs.getPreferred()))).toList();
    }

    @Transactional
    public void save(long user, Address a) {
        lockUser(user);
        String tag = a.tag == null || a.tag.isBlank() ? "" : text(a.tag, 10);
        String name = text(a.recipient, 30), detail = text(a.detail, 200), mobile = phone(a.phone);
        Integer preferred = a.primary || addresses(user).isEmpty() ? 1 : null;
        if (preferred != null)
            deliveryAddressMapper.update(Wrappers.<DeliveryAddress>lambdaUpdate()
                    .set(DeliveryAddress::getPreferred, null).eq(DeliveryAddress::getUserId, user)
                    .eq(DeliveryAddress::getPreferred, 1));
        if (a.id == null) {
            deliveryAddressMapper.insert(new DeliveryAddress().setUserId(user).setRecipient(name)
                    .setPhone(mobile).setDetail(detail).setTag(tag).setPreferred(preferred));
        } else if (deliveryAddressMapper.update(Wrappers.<DeliveryAddress>lambdaUpdate()
                .set(DeliveryAddress::getRecipient, name).set(DeliveryAddress::getPhone, mobile)
                .set(DeliveryAddress::getDetail, detail).set(DeliveryAddress::getTag, tag)
                .set(DeliveryAddress::getPreferred, preferred).eq(DeliveryAddress::getUserId, user)
                .eq(DeliveryAddress::getId, a.id)) != 1) {
            throw new BusinessException("地址不存在");
        }
    }

    @Transactional
    public void remove(long user, long id) {
        lockUser(user);
        if (deliveryAddressMapper.delete(Wrappers.<DeliveryAddress>lambdaQuery()
                .eq(DeliveryAddress::getUserId, user).eq(DeliveryAddress::getId, id)) != 1)
            throw new BusinessException("地址不存在");
    }

    public Application mine(long community,long user) {
        var a=applications(community,user).stream().findFirst().orElse(null);
        if(a==null) return null;
        var info=profiles.selectById(a.id);
        return info==null?a:new Application(a.id,a.shop,a.contact,a.phone,a.location,a.license,a.agreed,
            a.status,a.reason,info.getCategory(),info.getBank(),info.getTail());
    }

    public List<Application> applications(long community, Long user) {
        return shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getCommunityId, community)
                .eq(user != null, ShopApplication::getUserId, user)
                .orderByDesc(ShopApplication::getSubmittedAt)).stream().map(r -> new Application(r.getId().longValue(),r.getShop(),r.getContact(),r.getPhone(),
                r.getLocation(),r.getLicense(),true,r.getStatus(),r.getReason())).toList();
    }

    @Transactional
    public void submit(long community, long user, Application a) {
        if (!a.agreed || a.license == null || !a.license.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](jpg|jpeg|png|webp)"))
            throw new BusinessException("请上传营业执照并确认入驻须知");
        String shop = text(a.shop,80), contact = text(a.contact,30), location = text(a.location,200), mobile = phone(a.phone);
        lockUser(user);
        if (applications(community, user).isEmpty()) {
            shopApplicationMapper.insert(new ShopApplication().setShop(shop).setContact(contact)
                    .setPhone(mobile).setLocation(location).setLicense(a.license).setCommunityId(community)
                    .setUserId(user));
        } else if (shopApplicationMapper.update(Wrappers.<ShopApplication>lambdaUpdate()
                .set(ShopApplication::getShop, shop).set(ShopApplication::getContact, contact)
                .set(ShopApplication::getPhone, mobile).set(ShopApplication::getLocation, location)
                .set(ShopApplication::getLicense, a.license).set(ShopApplication::getStatus, "pending")
                .set(ShopApplication::getReason, "").set(ShopApplication::getSubmittedAt, LocalDateTime.now())
                .set(ShopApplication::getReviewerId, null).set(ShopApplication::getReviewedAt, null)
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getUserId, user)
                .eq(ShopApplication::getStatus, "rejected")) != 1)
            throw new BusinessException("申请已提交，不能重复提交");
        if (a.category!=null || a.bank!=null || a.tail!=null)
            profile(community,user,new Profile(a.category,a.bank,a.tail));
    }

    @Transactional
    public void review(long community, long reviewer, long id, boolean approve, String reason) {
        if (shopApplicationMapper.update(Wrappers.<ShopApplication>lambdaUpdate()
                .set(ShopApplication::getStatus, approve ? "approved" : "rejected")
                .set(ShopApplication::getReason, approve ? "" : text(reason,255))
                .set(ShopApplication::getReviewerId, reviewer).set(ShopApplication::getReviewedAt, LocalDateTime.now())
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getId, id)
                .eq(ShopApplication::getStatus, "pending")) != 1)
            throw new BusinessException("申请不存在或已审核");
    }
}
