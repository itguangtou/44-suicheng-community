package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.*;
import com.itguangtou.pojo.entity.*;
import java.time.*;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.core.env.Environment;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class ShopCollectionService {
    private final ShopApplicationMapper shops;
    private final ShopProfileMapper profiles;
    private final ShopApplymentMapper applications;
    private final ShopApplymentMaterialMapper materials;
    private final ShopApplymentLogMapper logs;
    private final ShopApplymentImages images;
    private final ApplymentStorage storage;
    private final Environment environment;
    private final Clock clock;
    private final Optional<ShopApplymentProvider> provider;
    private static final JsonMapper JSON = JsonMapper.builder().build();

    public record Summary(String id, String shop, String state) {}
    public record Event(String stage, String detail, LocalDateTime time) {}
    public record Status(String id, String shop, String state, boolean simulation, String subject, String reason,
                         int revision, String applyNo, String merchantNo, String accountTail, List<Event> history,
                         boolean permit, String license, String contact, String phone, Map<String,String> fields) {}
    private record Payload(Map<String,String> fields) {}

    static boolean simulation(Environment environment) {
        return environment.matchesProfiles("dev & !prod");
    }

    static String visibleState(String state, Environment environment) {
        if ("active".equals(state) || "frozen".equals(state)) return state;
        if (!simulation(environment)) return "unopened";
        // 旧版待物业复核的尾号资料不足以完成进件，允许补齐后重提。
        return "pending".equals(state) ? "draft" : state;
    }

    private ShopApplymentProvider channel() {
        if (!simulation(environment) || provider.isEmpty()) throw new BusinessException("微信支付进件暂未开放");
        return provider.get();
    }

    private ShopApplication shop(long id, Long user, Long community) {
        var row = shops.selectOne(Wrappers.<ShopApplication>lambdaQuery()
                .eq(ShopApplication::getId,id).eq(ShopApplication::getStatus,"approved")
                .eq(user != null,ShopApplication::getUserId,user)
                .eq(community != null,ShopApplication::getCommunityId,community).last("FOR UPDATE"));
        if (row == null) throw new BusinessException("无权使用该门店");
        return row;
    }

    private void checkPhotoOwner(long id, long user, boolean upload) {
        channel();
        var row = shops.selectOne(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getPayState).eq(ShopApplication::getId,id)
                .eq(ShopApplication::getUserId,user).eq(ShopApplication::getStatus,"approved"));
        if (row == null || (upload && !Set.of("unopened","pending","draft","rejected").contains(row.getPayState())))
            throw new BusinessException("该门店当前不可操作收款资料");
    }

    public String upload(long id, long user, String slot, org.springframework.web.multipart.MultipartFile file) {
        checkPhotoOwner(id,user,true);
        return images.save(id,user,slot,file);
    }

    public java.nio.file.Path photo(long id, long user, String slot, String name) {
        checkPhotoOwner(id,user,false);
        return images.resolve(id,user,slot,name);
    }

    private boolean permit(long id) {
        var profile = profiles.selectById(id);
        return profile != null && ("熟食热菜".equals(profile.getCategory()) || "粮油调味".equals(profile.getCategory()));
    }

    private Map<String,String> fields(long id) {
        var row = materials.selectById(id);
        return row == null ? Map.of() : JSON.readValue(storage.open(id,row.getPayload()),Payload.class).fields();
    }

    @Transactional
    public Status mine(long id, long user) {
        return status(shop(id,user,null), true);
    }

    @Transactional
    public Status detail(long id, long community) {
        return status(shop(id,null,community), false);
    }

    private Status status(ShopApplication s, boolean owner) {
        long id = s.getId();
        boolean demo = simulation(environment) && !"active".equals(s.getPayState());
        var app = demo ? applications.selectById(id) : null;
        if (app != null) sync(s,app);
        List<Event> events = demo ? logs.selectList(Wrappers.<ShopApplymentLog>lambdaQuery()
                .eq(ShopApplymentLog::getShopId,id).orderByDesc(ShopApplymentLog::getId).last("LIMIT 30"))
                .stream().map(e -> new Event(e.getStage(),e.getDetail(),e.getCreatedAt())).toList() : List.of();
        return new Status(String.valueOf(id),s.getShop(),visibleState(s.getPayState(),environment),demo,
                demo ? s.getPaySubject() : "", demo ? s.getPayReason() : "",app == null ? 0 : app.getRevision(),
                app == null ? null : app.getApplyNo(),app == null ? null : app.getMerchantNo(),
                demo ? s.getPayAccountTail() : null, events, owner && demo && permit(id),
                owner && demo ? s.getLicense() : null, owner && demo ? s.getContact() : null,
                owner && demo ? s.getPhone().replaceFirst("^(...).*?(....)$","$1****$2") : null,
                owner && demo && !Set.of("simulated","frozen").contains(s.getPayState()) ? fields(id) : Map.of());
    }

    public List<Summary> list(long community) {
        return shops.selectList(Wrappers.<ShopApplication>lambdaQuery()
                .select(ShopApplication::getId,ShopApplication::getShop,ShopApplication::getPayState)
                .eq(ShopApplication::getCommunityId,community).eq(ShopApplication::getStatus,"approved"))
                .stream().map(s -> new Summary(s.getId().toString(),s.getShop(),visibleState(s.getPayState(),environment))).toList();
    }

    private ShopApplyment current(ShopApplication s, int revision, String... allowed) {
        var app = applications.selectById(s.getId());
        if (app == null) app = new ShopApplyment().setShopId(s.getId()).setRevision(0);
        if (app.getRevision()!=revision || !List.of(allowed).contains(s.getPayState()))
            throw new BusinessException("进度已更新，请刷新后再操作");
        return app;
    }

    @Transactional
    public void save(long id, long user, ApplymentForm form, boolean submit) {
        var api = channel();
        var s = shop(id,user,null);
        var app = current(s,form.revision(),"unopened","draft","pending","rejected");
        var data = form.checked(submit,permit(id),LocalDate.now(clock));
        if (submit && "contact".equals(data.get("mobile")) && (s.getPhone()==null || !s.getPhone().matches("1[3-9][0-9]{9}")))
            throw new ApplymentForm.FieldError("mobile","入驻联系电话无效，请取消使用联系人电话并填写手机号");
        for (String slot : ShopApplymentImages.SLOTS) {
            if (!data.containsKey(slot)) continue;
            try {
                images.resolve(id,user,slot,data.get(slot));
            } catch (BusinessException e) {
                throw ApplymentForm.imageError(slot);
            }
        }
        if (submit && !data.containsKey("license") && (s.getLicense()==null || s.getLicense().isBlank()))
            throw new ApplymentForm.FieldError("license","请上传营业执照");
        var material = new ShopApplymentMaterial().setShopId(id).setPayload(storage.seal(id,JSON.writeValueAsString(new Payload(data))));
        if (materials.selectById(id)==null) materials.insert(material);
        else materials.updateById(material);
        String account = data.get("account");
        s.setPaySubject(form.subject()).setPayAccountTail(account == null ? null : account.substring(account.length()-4));
        if (submit) {
            app.setApplyNo(api.submit(id,form.subject(),data));
            transition(s,app,"verifying","已提交资料，等待身份验证");
        } else {
            transition(s,app,"rejected".equals(s.getPayState()) ? "rejected" : "draft",null);
        }
    }

    @Transactional
    public void revise(long id, long user, int revision) {
        channel();
        var s = shop(id,user,null);
        var app = current(s,revision,"verifying");
        app.setApplyNo(null).setDueAt(null);
        transition(s,app,"draft","已返回修改，等待重新提交");
    }

    @Transactional
    public void verify(long id, long user, int revision) {
        channel();
        var s = shop(id,user,null);
        var app = current(s,revision,"verifying");
        app.setDueAt(LocalDateTime.now(clock).plusSeconds(12));
        transition(s,app,"auditing","已确认身份及账户资料，等待审核");
    }

    @Transactional
    public void sign(long id, long user, int revision) {
        var api = channel();
        var s = shop(id,user,null);
        var app = current(s,revision,"signing");
        if (app.getApplyNo()==null) app.setApplyNo("DEV-legacy-"+id);
        app.setMerchantNo(api.sign(id,app.getApplyNo()));
        transition(s,app,"simulated","收款申请流程已完成");
    }

    @Transactional
    public void refreshDue(long id) {
        var s = shop(id,null,null);
        sync(s,applications.selectById(id));
    }

    private void sync(ShopApplication s, ShopApplyment app) {
        if (app==null || !"auditing".equals(s.getPayState()) || app.getDueAt()==null
                || app.getDueAt().isAfter(LocalDateTime.now(clock))) return;
        String reason = channel().review(app.getApplyNo(),fields(s.getId()));
        app.setDueAt(null);
        transition(s,app,reason.isEmpty() ? "signing" : "rejected",reason.isEmpty() ? "审核通过，等待商家签约" : reason);
    }

    // 先锁门店，再核对版本号。进度、工作台状态和事件在同一事务写入。
    private void transition(ShopApplication s, ShopApplyment app, String stage, String detail) {
        var now = LocalDateTime.now(clock);
        app.setRevision(app.getRevision()+1);
        if (app.getRevision()==1) applications.insert(app);
        else applications.update(Wrappers.<ShopApplyment>lambdaUpdate()
                .eq(ShopApplyment::getShopId,s.getId()).set(ShopApplyment::getRevision,app.getRevision())
                .set(ShopApplyment::getApplyNo,app.getApplyNo()).set(ShopApplyment::getDueAt,app.getDueAt())
                .set(ShopApplyment::getMerchantNo,app.getMerchantNo()));
        s.setPayState(stage).setPayUpdatedAt(now);
        if (detail!=null) {
            s.setPayReason("rejected".equals(stage) ? detail : "");
            logs.insert(new ShopApplymentLog().setShopId(s.getId()).setApplyNo(app.getApplyNo())
                    .setStage(stage).setDetail(detail).setCreatedAt(now));
        }
        shops.update(Wrappers.<ShopApplication>lambdaUpdate().eq(ShopApplication::getId,s.getId())
                .set(ShopApplication::getPayState,stage).set(ShopApplication::getPayReason,s.getPayReason())
                .set(ShopApplication::getPaySubject,s.getPaySubject()).set(ShopApplication::getPayUpdatedAt,now)
                .set(ShopApplication::getPayAccountTail,s.getPayAccountTail()));
    }
}
