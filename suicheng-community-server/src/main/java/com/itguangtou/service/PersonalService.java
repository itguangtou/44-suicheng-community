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
import java.util.Map;
import java.util.stream.Collectors;
import com.itguangtou.mapper.CommunityMapper;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.entity.ShopProfile;
import com.itguangtou.enums.EnableStatusEnum;

@Service
@RequiredArgsConstructor
public class PersonalService {
    private final com.itguangtou.mapper.InboxQueryMapper messages;
    public List<com.itguangtou.mapper.InboxQueryMapper.Message> inbox(long community,long user) {
        return messages.inbox(community,user,ShopCollectionService.simulation(environment));
    }
    private final DeliveryAddressMapper deliveryAddressMapper;
    private final ShopApplicationMapper shopApplicationMapper;
    private final UserMapper userMapper;
    private final com.itguangtou.mapper.ShopProfileMapper profiles;

    private final CommunityMapper communities;
    private final org.springframework.core.env.Environment environment;

    public record Onboarding(String communityId, String communityName, Application application) {}

    public List<Onboarding> onboarding(long user) {
        var rows = shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getUserId, user).orderByDesc(ShopApplication::getId));
        var byCommunity = rows.stream().collect(Collectors.groupingBy(ShopApplication::getCommunityId));
        Map<Long, ShopProfile> details = rows.isEmpty() ? Map.of() : profiles.selectList(
                Wrappers.<ShopProfile>lambdaQuery().in(ShopProfile::getShopId, rows.stream().map(ShopApplication::getId).toList()))
                .stream().collect(Collectors.toMap(ShopProfile::getShopId, r -> r));
        return communities.selectList(Wrappers.<Community>lambdaQuery()
                .select(Community::getId, Community::getName)
                .eq(Community::getStatus, EnableStatusEnum.ENABLED)
                .orderByAsc(Community::getId)).stream().flatMap(c -> {
            String id = c.getId().toString();
            var shops = byCommunity.get(c.getId());
            if (shops == null) return java.util.stream.Stream.of(new Onboarding(id, c.getName(), null));
            return shops.stream().map(row -> new Onboarding(id, c.getName(), application(row, details.get(row.getId()))));
        }).toList();
    }

    @Transactional
    public void applyTo(long community, long user, Application data) {
        if (communities.selectCount(Wrappers.<Community>lambdaQuery()
                .eq(Community::getId, community).eq(Community::getStatus, EnableStatusEnum.ENABLED)) == 0)
            throw new BusinessException("该小区暂不接受入驻申请");
        if (data.category == null || data.category.isBlank()) throw new BusinessException("请选择经营类目");
        saveApplication(community, user, new Application(data.id, data.shop, data.contact, data.phone, data.location,
                data.license, data.agreed, null, null, data.category, null, null), false);
    }

    public record Profile(String category,String bank,String tail) {}
    @Transactional
    public void profile(long community,long user,long shopId,Profile p) {
        String category=text(p.category,32);
        String bank=p.bank==null?"":p.bank.strip(), tail=p.tail==null?"":p.tail.strip();
        if ((!bank.isEmpty() || !tail.isEmpty()) && (!bank.matches("[一-龥a-zA-Z（）() ]{2,40}") || !tail.matches("[0-9]{4}")))
            throw new BusinessException("请填写银行名称和四位尾号");
        var shop=shopApplicationMapper.selectOne(Wrappers.<ShopApplication>lambdaQuery()
            .eq(ShopApplication::getId,shopId).eq(ShopApplication::getUserId,user).eq(ShopApplication::getCommunityId,community).last("FOR UPDATE"));
        if(shop==null) throw new BusinessException("请先提交入驻申请");
        var data=new com.itguangtou.pojo.entity.ShopProfile().setShopId(shop.getId()).setCategory(category).setBank(bank).setTail(tail);
        if(profiles.selectById(shop.getId())==null) profiles.insert(data);
        else profiles.updateById(data);
    }

    public record Address(Long id, String recipient, String phone, String detail, String tag, boolean primary) {}
    public record Application(Long id, String shop, String contact, String phone, String location,
                              String license, boolean agreed, String status, String reason,
                              String category, String bank, String tail, LocalDateTime submittedAt,
                              LocalDateTime reviewedAt, LocalDateTime payUpdatedAt) {
        public Application(Long id,String shop,String contact,String phone,String location,String license,
                           boolean agreed,String status,String reason,String category,String bank,String tail) {
            this(id,shop,contact,phone,location,license,agreed,status,reason,category,bank,tail,null,null,null);
        }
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

    private Application application(ShopApplication row, ShopProfile info) {
        return new Application(row.getId(), row.getShop(), row.getContact(), row.getPhone(), row.getLocation(),
                row.getLicense(), true, row.getStatus(), row.getReason(), info == null ? null : info.getCategory(),
                info == null ? null : info.getBank(), info == null ? null : info.getTail(),
                row.getSubmittedAt(), row.getReviewedAt(), row.getPayUpdatedAt());
    }

    public Application mine(long community, long user) {
        var row = shopApplicationMapper.selectOne(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getUserId, user)
                .orderByDesc(ShopApplication::getSubmittedAt, ShopApplication::getId).last("LIMIT 1"));
        return row == null ? null : application(row, profiles.selectById(row.getId()));
    }

    public List<Application> approvalQueue(long community) {
        var rows = shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getCommunityId, community));
        rows.sort(AdminQueue.applications());
        return withCategories(rows);
    }

    public List<Application> applications(long community, Long user) {
        var rows = shopApplicationMapper.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getCommunityId, community)
                .eq(user != null, ShopApplication::getUserId, user)
                .orderByDesc(ShopApplication::getSubmittedAt));
        return withCategories(rows);
    }

    private List<Application> withCategories(List<ShopApplication> rows) {
        if (rows.isEmpty()) return List.of();
        var details = profiles.selectList(Wrappers.<ShopProfile>lambdaQuery()
                .select(ShopProfile::getShopId, ShopProfile::getCategory)
                .in(ShopProfile::getShopId, rows.stream().map(ShopApplication::getId).toList()))
                .stream().collect(Collectors.toMap(ShopProfile::getShopId, r -> r));
        return rows.stream().map(r -> application(r, details.get(r.getId()))).toList();
    }

    @Transactional
    public void submit(long community, long user, Application a) {
        saveApplication(community, user, a, true);
    }

    private void saveApplication(long community, long user, Application a, boolean legacy) {
        if (!a.agreed || a.license == null || !a.license.matches("/api/uploads/[0-9]{8}/[a-fA-F0-9]{32}[.](jpg|jpeg|png|webp)"))
            throw new BusinessException("请上传营业执照并确认入驻须知");
        String shop = text(a.shop,80), contact = text(a.contact,30), location = text(a.location,200), mobile = phone(a.phone);
        lockUser(user);
        Long target = a.id;
        // 兼容旧版未传申请编号的单店重提；多店必须按编号定位。
        if (legacy && target == null) {
            var existing = applications(community, user);
            if (existing.size() == 1 && "rejected".equals(existing.get(0).status())) target = existing.get(0).id();
        }
        var duplicate = shopApplicationMapper.selectOne(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getUserId, user)
                .eq(ShopApplication::getShop, shop).eq(ShopApplication::getLocation, location));
        if (duplicate != null && !duplicate.getId().equals(target)) {
            throw new BusinessException("该小区已有同名同地址的门店申请，请查看原申请");
        }
        if (target == null) {
            var row = new ShopApplication().setShop(shop).setContact(contact)
                    .setPhone(mobile).setLocation(location).setLicense(a.license).setCommunityId(community)
                    .setUserId(user);
            shopApplicationMapper.insert(row);
            target = row.getId();
        } else if (shopApplicationMapper.update(Wrappers.<ShopApplication>lambdaUpdate()
                .eq(ShopApplication::getId, target)
                .set(ShopApplication::getShop, shop).set(ShopApplication::getContact, contact)
                .set(ShopApplication::getPhone, mobile).set(ShopApplication::getLocation, location)
                .set(ShopApplication::getLicense, a.license).set(ShopApplication::getStatus, "pending")
                .set(ShopApplication::getReason, "").set(ShopApplication::getSubmittedAt, LocalDateTime.now())
                .set(ShopApplication::getReviewerId, null).set(ShopApplication::getReviewedAt, null)
                .eq(ShopApplication::getCommunityId, community).eq(ShopApplication::getUserId, user)
                .eq(ShopApplication::getStatus, "rejected")) != 1)
            throw new BusinessException("申请已提交，不能重复提交");
        if (a.category!=null || a.bank!=null || a.tail!=null)
            profile(community,user,target,new Profile(a.category,a.bank,a.tail));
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
