package com.itguangtou.service;

import java.time.LocalDateTime;

import com.itguangtou.exception.BusinessException;
import lombok.RequiredArgsConstructor;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.mapper.FeeAdjustmentMapper;
import com.itguangtou.mapper.FeeBasisMapper;
import com.itguangtou.mapper.FeeBillMapper;
import com.itguangtou.mapper.FeeFollowMapper;
import com.itguangtou.mapper.FeeQueryMapper;
import com.itguangtou.mapper.FeeReceiptMapper;
import com.itguangtou.mapper.FeeStandardMapper;
import com.itguangtou.mapper.HouseMapper;
import com.itguangtou.pojo.entity.FeeAdjustment;
import com.itguangtou.pojo.entity.FeeBasis;
import com.itguangtou.pojo.entity.FeeBill;
import com.itguangtou.pojo.entity.FeeFollow;
import com.itguangtou.pojo.entity.FeeReceipt;
import com.itguangtou.pojo.entity.FeeStandard;
import com.itguangtou.pojo.entity.House;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import tools.jackson.databind.json.JsonMapper;

@Service
@RequiredArgsConstructor
public class FeeService {
    private final com.itguangtou.mapper.SimulationQueryMapper sim;
    private final FeeAdjustmentMapper feeAdjustmentMapper;
    private final FeeBasisMapper feeBasisMapper;
    private final FeeBillMapper feeBillMapper;
    private final FeeFollowMapper feeFollowMapper;
    private final FeeReceiptMapper feeReceiptMapper;
    private final FeeStandardMapper feeStandardMapper;
    private final HouseMapper houseMapper;
    private final FeeQueryMapper queries;

    public record Bill(String id, String room, String owner, String cycleText, String item, long amount,
                       String status, String receiptNo, String payTime, String method, boolean urged, String houseId, String basis,
                       String batchNo, String voidBy, String voidAt, String voidReason, Long receiptAmount) {}
    public record Charge(String houseId,String room,long amount,String basis) {}
    public record Batch(String cycle,String item,long amount,List<Long> houseIds,boolean byArea,String previewKey,
                        Long standardId,int revision) {
        public Batch(String cycle,String item,long amount,List<Long> houseIds,boolean byArea,String previewKey) {
            this(cycle,item,amount,houseIds,byArea,previewKey,null,0);
        }
    }
    public record IssueSummary(int households, int existing, int added, long total, String previewKey) {}

    // 按房屋 ID 排序后核对整批明细，避免等额换户或计费依据变更后误发。
    private static final JsonMapper JSON = JsonMapper.builder().build();

    private static String previewKey(long community, Batch batch, List<ChargeHouse> houses, List<Charge> charges) {
        var snapshot = Arrays.asList(community, batch.cycle, batch.item.strip(), batch.amount, batch.byArea,
            batch.standardId, batch.revision, houses.stream().map(ChargeHouse::id).toList(), charges);
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(JSON.writeValueAsBytes(snapshot)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    public record Review(long houseId, List<Long> ids) {}
    public record Adjustment(long previous,long amount,String reason) {}
    public record Follow(String room, String item, String note, String time, String id, String cycle,
                         String staffId, String revokedBy, String revokedAt, String revokeReason) {}
    public record Home(String id, String room, String building) {}
    public record Standard(String id, String item, long amount, boolean byArea, String scope,
                           String building, List<Long> houseIds, String startMonth, String endMonth,
                           boolean enabled, int revision) {}

    public List<Home> homes(long community, Long user) {
        return queries.homes(community, user).stream().map(r -> new Home(r.getId(),r.getFullRoom(),r.getBuilding())).toList();
    }

    private Standard toStandard(FeeStandard rule) {
        String ids = rule.getHouseIds();
        return new Standard(rule.getId().toString(), rule.getItem(), rule.getAmount(), rule.getByArea(),
                rule.getScopeType(), rule.getBuilding(),
                ids == null ? List.of() : Arrays.stream(ids.split(",")).map(Long::valueOf).toList(),
                rule.getStartMonth(), rule.getEndMonth(), rule.getEnabled(), rule.getRevision());
    }

    public List<Standard> standards(long community) {
        return feeStandardMapper.selectList(Wrappers.<FeeStandard>lambdaQuery()
                .isNull(FeeStandard::getRemovedAt).eq(FeeStandard::getCommunityId, community).orderByDesc(FeeStandard::getEnabled, FeeStandard::getId)).stream().map(this::toStandard).toList();
    }

    private static boolean validMonth(String value) {
        return value != null && value.matches("[1-9][0-9]{3}-(0[1-9]|1[0-2])");
    }

    @Transactional
    public void saveStandard(long community, long staff, Standard rule) {
        if (rule.item == null || rule.item.isBlank() || rule.item.length()>60 || rule.amount<=0 ||
            rule.amount>100000000 || !validMonth(rule.startMonth) ||
            (rule.endMonth!=null && (!validMonth(rule.endMonth) || rule.endMonth.compareTo(rule.startMonth)<0)))
            throw new BusinessException("请检查收费项目、单价和生效账期");
        String building = null, ids = null;
        if ("building".equals(rule.scope)) {
            if (rule.building == null || homes(community,null).stream().noneMatch(h -> rule.building.equals(h.building)))
                throw new BusinessException("请选择本小区楼栋");
            building = rule.building;
        } else if ("houses".equals(rule.scope)) {
            Set<Long> allowed = new HashSet<>();
            for (Home home : homes(community,null)) allowed.add(Long.valueOf(home.id));
            if (rule.houseIds == null || rule.houseIds.isEmpty() || !allowed.containsAll(rule.houseIds))
                throw new BusinessException("请选择本小区房屋");
            ids = String.join(",",rule.houseIds.stream().distinct().map(String::valueOf).toList());
        } else if (!"all".equals(rule.scope)) throw new BusinessException("请选择出账范围");
        if (rule.id == null) {
            feeStandardMapper.insert(new FeeStandard().setCommunityId(community).setItem(rule.item.strip())
                    .setAmount(rule.amount).setByArea(rule.byArea).setScopeType(rule.scope).setBuilding(building)
                    .setHouseIds(ids).setStartMonth(rule.startMonth).setEndMonth(rule.endMonth)
                    .setEnabled(rule.enabled).setOperatorId(staff));
        } else if (feeStandardMapper.update(Wrappers.<FeeStandard>lambdaUpdate()
                .set(FeeStandard::getItem, rule.item.strip()).set(FeeStandard::getAmount, rule.amount)
                .set(FeeStandard::getByArea, rule.byArea).set(FeeStandard::getScopeType, rule.scope)
                .set(FeeStandard::getBuilding, building).set(FeeStandard::getHouseIds, ids)
                .set(FeeStandard::getStartMonth, rule.startMonth).set(FeeStandard::getEndMonth, rule.endMonth)
                .set(FeeStandard::getEnabled, rule.enabled).set(FeeStandard::getOperatorId, staff)
                .set(FeeStandard::getUpdatedAt, LocalDateTime.now()).setIncrBy(FeeStandard::getRevision, 1)
                .isNull(FeeStandard::getRemovedAt).eq(FeeStandard::getCommunityId, community).eq(FeeStandard::getId, Long.valueOf(rule.id))
                .eq(FeeStandard::getRevision, rule.revision))!=1)
            throw new BusinessException("标准已变更，请刷新后重试");
    }

    private Batch resolveStandard(long community, Batch request) {
        var rules = feeStandardMapper.selectList(Wrappers.<FeeStandard>lambdaQuery()
                .isNull(FeeStandard::getRemovedAt).eq(FeeStandard::getCommunityId, community).eq(FeeStandard::getId, request.standardId)
                .last("FOR UPDATE")).stream().map(this::toStandard).toList();
        if (rules.isEmpty()) throw new BusinessException("未找到本小区收费标准");
        var rule = rules.get(0);
        if (!rule.enabled || rule.revision!=request.revision || request.cycle.compareTo(rule.startMonth)<0 ||
            (rule.endMonth!=null && request.cycle.compareTo(rule.endMonth)>0))
            throw new BusinessException("标准已变更或不在生效期，请重新选择");
        List<Long> ids = switch (rule.scope) {
            case "all" -> null;
            case "building" -> houseMapper.selectList(Wrappers.<House>lambdaQuery().select(House::getId)
                    .eq(House::getCommunityId, community).eq(House::getBuilding, rule.building).last("FOR UPDATE")).stream().map(House::getId).toList();
            case "houses" -> rule.houseIds;
            default -> throw new BusinessException("收费范围无效");
        };
        return new Batch(request.cycle,rule.item,rule.amount,ids,rule.byArea,request.previewKey,
            request.standardId,rule.revision);
    }

    public List<Bill> bills(Long community, Long user) {
        return ledger(community,user,false);
    }

    public List<Bill> adminLedger(long community) {
        return ledger(community,null,true);
    }

    private List<Bill> ledger(Long community, Long user, boolean archive) {
        if (community == null && user == null) throw new BusinessException("缺少查询范围");
        return queries.bills(community, user, archive).stream().map(r -> new Bill(r.getId(),r.getFullRoom(), user == null ? r.getOwnerName() : "",
                r.getCycle(),r.getItem(),r.getAmount().longValue(),
                r.getVoidAt()!=null ? "void" : r.getReceiptNo()==null ? "unpaid" : "paid",r.getReceiptNo(),
                r.getPaidAt(),r.getMethod(),r.getReminded(),r.getHouseId(),r.getPricing(),
                archive ? r.getBatchNo() : null,r.getVoidBy(),r.getVoidAt(),r.getVoidReason(),r.getReceiptAmount())).toList();
    }

    // 核对只读，不创建支付单，不销账。
    public List<Bill> review(long community, long user, Review request) {
        var ids = selected(request.ids);
        var lines = bills(community,user).stream()
            .filter(b -> b.houseId.equals(String.valueOf(request.houseId)) && ids.contains(Long.valueOf(b.id))
                && "unpaid".equals(b.status)).toList();
        if (lines.size()!=request.ids.size()) throw new BusinessException("账单状态或房屋授权已变化，请刷新后重选");
        return lines;
    }

    @Transactional
    public IssueSummary issue(long community, Batch request, boolean preview) {
        return issue(community,request,preview,null);
    }

    @Transactional
    public IssueSummary issue(long community, Batch request, boolean preview, Long staff) {
        if (!validMonth(request.cycle)) throw new BusinessException("请选择出账月份");
        Batch batch = request.standardId == null ? request : resolveStandard(community,request);
        if (batch.amount <= 0 || batch.amount > 100000000 || batch.item == null || batch.item.isBlank()
                || batch.item.length()>60)
            throw new BusinessException("请检查科目、金额和账期");

        var houses=houseMapper.selectList(Wrappers.<House>lambdaQuery()
                .select(House::getId, House::getFullRoom, House::getArea).eq(House::getCommunityId, community)
                .orderByAsc(House::getId).last(!preview, "FOR UPDATE")).stream()
                .map(r -> new ChargeHouse(r.getId(), r.getFullRoom(), r.getArea()))
                .collect(java.util.stream.Collectors.toCollection(ArrayList::new));
        if (batch.houseIds!=null) {
            var scope = new HashSet<>(batch.houseIds);
            if (scope.isEmpty() || !new HashSet<>(houses.stream().map(ChargeHouse::id).toList()).containsAll(scope))
                throw new BusinessException("房屋范围无效");
            houses.removeIf(h->!scope.contains(h.id));
        }
        var existing=new HashSet<>(feeBillMapper.selectList(Wrappers.<FeeBill>lambdaQuery().select(FeeBill::getHouseId)
                .eq(FeeBill::getCommunityId, community).eq(FeeBill::getCycle, batch.cycle).eq(FeeBill::getActive,1)
                .eq(FeeBill::getItem, batch.item.strip())).stream().map(FeeBill::getHouseId).toList());
        var charges=new ArrayList<Charge>();
        for (var h:houses) {
            if (existing.contains(h.id)) continue;
            if (batch.byArea && (h.area==null || h.area.signum()<=0))
                throw new BusinessException("请先核实房屋面积 "+h.room);
            long amount=batch.byArea?h.area.multiply(BigDecimal.valueOf(batch.amount)).setScale(0,RoundingMode.HALF_UP).longValueExact():batch.amount;
            if (amount<=0 || amount>100000000) throw new BusinessException("请核实金额 "+h.room);
            String price = BigDecimal.valueOf(batch.amount,2).toPlainString();
            String basis = batch.byArea ? h.area.stripTrailingZeros().toPlainString()+"㎡ × "+price+"元/㎡" : "每户 "+price+"元";
            charges.add(new Charge(String.valueOf(h.id),h.room,amount,basis));
        }
        String key = previewKey(community, batch, houses, charges);
        var summary = new IssueSummary(houses.size(), houses.size()-charges.size(), charges.size(),
            charges.stream().mapToLong(Charge::amount).sum(), key);
        if (!preview) {
            if (charges.isEmpty() || !key.equals(batch.previewKey)) throw new BusinessException("房屋或账单已变动，请重新预览");
            String batchNo="CZ"+UUID.randomUUID().toString().replace("-","").substring(0,16).toUpperCase(Locale.ROOT);
            for (var c:charges) {
                FeeBill bill = new FeeBill().setBatchNo(batchNo).setIssuedBy(staff).setCommunityId(community).setHouseId(Long.valueOf(c.houseId))
                        .setCycle(batch.cycle).setItem(batch.item.strip()).setAmount(c.amount);
                feeBillMapper.insert(bill);
                feeBasisMapper.insert(new FeeBasis().setBillId(bill.getId()).setStandardId(batch.standardId)
                        .setRevision(batch.revision).setBasis(c.basis));
            }
        }
        return summary;
    }
    private record ChargeHouse(long id,String room,BigDecimal area) {}

    @Transactional
    public void correct(long community,long staff,long id,Adjustment a) {
        if (a.amount<=0 || a.amount>100000000 || a.previous==a.amount || a.reason==null ||
            a.reason.isBlank() || a.reason.length()>200) throw new BusinessException("请核对更正金额和原因");
        if (feeBillMapper.update(Wrappers.<FeeBill>lambdaUpdate().set(FeeBill::getAmount, a.amount)
                .eq(FeeBill::getCommunityId, community).eq(FeeBill::getId, id).eq(FeeBill::getActive,1).isNull(FeeBill::getReceiptNo)
                .eq(FeeBill::getAmount, a.previous))!=1) throw new BusinessException("账单已变动或已入账，请刷新");
        feeAdjustmentMapper.insert(new FeeAdjustment().setBillId(id).setStaffId(staff)
                .setPreviousAmount(a.previous).setAmount(a.amount).setReason(a.reason.strip()));
    }

    private static Set<Long> selected(List<Long> ids) {
        if (ids == null || ids.isEmpty() || ids.size()>500 || ids.stream().anyMatch(Objects::isNull))
            throw new BusinessException("请勾选 1 至 500 笔账单");
        return new TreeSet<>(ids);
    }

    @Transactional
    public void follow(long community, long staff, String type, List<Long> ids, String note) {
        if (note==null || note.isBlank() || note.length()>200) throw new BusinessException("请填写跟进内容");
        for (Long id : selected(ids)) {
            if (feeBillMapper.selectList(Wrappers.<FeeBill>lambdaQuery().select(FeeBill::getId)
                    .eq(FeeBill::getId, id).eq(FeeBill::getCommunityId, community).eq(FeeBill::getActive,1).isNull(FeeBill::getReceiptNo)
                    .last("FOR UPDATE")).isEmpty()) throw new BusinessException("账单已缴或不在当前小区");
            feeFollowMapper.insert(new FeeFollow().setBillId(id).setStaffId(staff).setStaffType(type)
                    .setNote(note.strip()));
        }
    }

    public List<Follow> history(long community) {
        return queries.followHistory(community).stream().map(r -> new Follow(r.getFullRoom(),r.getItem(),r.getNote(),r.getCreatedAt(),
                r.getId(),r.getCycle(),r.getStaffId(),r.getRevokedBy(),r.getRevokedAt(),r.getRevokeReason())).toList();
    }

    public record Simulation(long houseId, List<Long> ids, long expectedAmount,Long voucherId) {
        public Simulation(long houseId,List<Long> ids,long expectedAmount) { this(houseId,ids,expectedAmount,null); }
    }

    @Transactional
    public String simulate(long community, long user, Simulation request) {
        var bills = selected(request.ids);
        if (bills.size()!=request.ids.size()) throw new BusinessException("请勿重复选择账单");
        // 同一付款人和首笔账单只允许一次结算，重试时再核对整组明细。
        String channel = "SIM:" + user + ":" + bills.iterator().next();
        return settle(user, bills, channel, request.expectedAmount, "模拟支付", community, request.houseId,request.voucherId);
    }

    // Only invoked after payment confirmation. Never accept a channel result from the mini program.
    @Transactional
    public String confirm(long user, List<Long> ids, String channel, long received, String method) {
        return settle(user, selected(ids), channel, received, method, null, null,null);
    }

    private String settle(long user, Set<Long> bills, String channel, long received, String method,
                          Long community, Long expectedHouse,Long voucher) {
        boolean alreadyPaid = false;
        long sum = 0;
        Long house = null;
        for (Long id : bills) {
            var amounts = queries.lockBill(id, user);
            if (amounts.size()!=1) throw new BusinessException("账单不可支付");
            var row = amounts.get(0);
            Long current = row.getHouseId();
            if (community != null && (!community.equals(row.getCommunityId()) || !expectedHouse.equals(current)))
                throw new BusinessException("账单所属房屋或小区不符");
            alreadyPaid |= row.getReceiptNo()!=null;
            if (house!=null && !house.equals(current)) throw new BusinessException("不同房屋请分开缴费");
            house = current;
            sum = Math.addExact(sum,row.getAmount());
        }

        var previous = feeReceiptMapper.selectList(Wrappers.<FeeReceipt>lambdaQuery().select(FeeReceipt::getReceiptNo)
                .eq(FeeReceipt::getChannelId, channel).eq(FeeReceipt::getPayerId, user)
                .eq(FeeReceipt::getAmount, received)).stream().map(FeeReceipt::getReceiptNo).toList();
        if (!previous.isEmpty()) {
            var linked = feeBillMapper.selectList(Wrappers.<FeeBill>lambdaQuery().select(FeeBill::getId)
                    .eq(FeeBill::getReceiptNo, previous.get(0))).stream().map(FeeBill::getId).toList();
            if (!new TreeSet<>(linked).equals(bills)) throw new BusinessException("交易明细不符");
            if (community!=null && !Objects.equals(voucher,sim.redeemed(previous.get(0))))
                throw new BusinessException("优惠券与原交易不符");
            return previous.get(0);
        }
        if (alreadyPaid) throw new BusinessException("账单已支付，请刷新后查看缴费记录");
        long discount=0;
        if (voucher!=null) {
            Long amount=sim.feeVoucher(voucher,user,community,sum);
            if(amount==null) throw new BusinessException("物业券已失效或未达使用门槛");
            discount=Math.min(sum,amount);
        }
        if (sum-discount!=received) throw new BusinessException("支付金额不符");
        String receipt = (community == null ? "F" : "SIM-")+UUID.randomUUID().toString().replace("-","");
        feeReceiptMapper.insert(new FeeReceipt().setReceiptNo(receipt).setPayerId(user)
                .setChannelId(channel).setAmount(received).setMethod(method));
        if(voucher!=null) {
            if(sim.redeem(voucher,receipt.substring(4))!=1) throw new BusinessException("物业券已使用");
            sim.discount(receipt,voucher,discount);
        }
        for (Long id : bills)
            if (feeBillMapper.update(Wrappers.<FeeBill>lambdaUpdate().set(FeeBill::getReceiptNo, receipt)
                    .eq(FeeBill::getId, id).eq(FeeBill::getActive,1).isNull(FeeBill::getReceiptNo))!=1)
                throw new BusinessException("账单已支付");
        return receipt;
    }
}
