package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.*;
import com.itguangtou.pojo.entity.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
public class FeeAdminService {
    private final FeeStandardMapper standards;
    private final FeeBasisMapper basis;
    private final FeeBillMapper bills;
    private final FeeFollowMapper follows;
    private final FeeQueryMapper queries;

    public record VoidRequest(List<Long> ids, String batchNo, int count, long amount, String reason) {}

    static String reason(String text) {
        if (text==null || text.isBlank() || text.length()>200) throw new BusinessException("请填写 1 至 200 字原因");
        return text.strip();
    }

    public List<FeeQueryMapper.BatchRow> batches(long community) {
        return queries.batches(community);
    }

    @Transactional
    public void removeStandard(long community, long staff, long id, int revision) {
        // 与出账锁定同一条标准，已作废的账单仍保留引用。
        var rule = standards.selectOne(Wrappers.<FeeStandard>lambdaQuery()
                .eq(FeeStandard::getId,id).eq(FeeStandard::getCommunityId,community)
                .eq(FeeStandard::getRevision,revision).isNull(FeeStandard::getRemovedAt).last("FOR UPDATE"));
        if (rule==null) throw new BusinessException("标准已变更，请刷新");
        if (basis.exists(Wrappers.<FeeBasis>lambdaQuery().eq(FeeBasis::getStandardId,id)))
            throw new BusinessException("已出过账，请停用该标准以保留历史依据");
        standards.update(Wrappers.<FeeStandard>lambdaUpdate().eq(FeeStandard::getId,id)
                .set(FeeStandard::getOperatorId,staff).set(FeeStandard::getEnabled,false)
                .set(FeeStandard::getRemovedAt,LocalDateTime.now()));
    }

    @Transactional
    public void voidBills(long community, long staff, VoidRequest request) {
        String note = reason(request.reason);
        var scope = Wrappers.<FeeBill>lambdaQuery().eq(FeeBill::getCommunityId,community)
                .eq(FeeBill::getActive,1).isNull(FeeBill::getReceiptNo);
        if (request.batchNo!=null) {
            if (request.ids!=null || request.batchNo.isBlank()) throw new BusinessException("请核对出账批次");
            scope.eq(FeeBill::getBatchNo,request.batchNo);
        } else {
            if (request.ids==null || request.ids.isEmpty() || request.ids.size()>500 ||
                    request.ids.size()!=request.count || request.ids.stream().anyMatch(java.util.Objects::isNull))
                throw new BusinessException("请选择 1 至 500 笔未缴账单");
            scope.in(FeeBill::getId,request.ids);
        }
        var rows=bills.selectList(scope.select(FeeBill::getId,FeeBill::getAmount)
                .orderByAsc(FeeBill::getId).last("FOR UPDATE"));
        if (rows.isEmpty() || rows.size()!=request.count ||
                rows.stream().mapToLong(FeeBill::getAmount).sum()!=request.amount)
            throw new BusinessException("未缴笔数或金额已变化，请刷新后重新确认");
        // NULL 退出有效账单的唯一约束，保留原行、跟进及计费依据。
        var now=LocalDateTime.now();
        for (int start=0; start<rows.size(); start+=500) {
            var ids=rows.subList(start,Math.min(rows.size(),start+500)).stream().map(FeeBill::getId).toList();
            int changed=bills.update(Wrappers.<FeeBill>lambdaUpdate().in(FeeBill::getId,ids)
                    .eq(FeeBill::getCommunityId,community).eq(FeeBill::getActive,1).isNull(FeeBill::getReceiptNo)
                    .set(FeeBill::getActive,null).set(FeeBill::getVoidAt,now)
                    .set(FeeBill::getVoidBy,staff).set(FeeBill::getVoidReason,note));
            if (changed!=ids.size()) throw new BusinessException("账单已变化，未作废");
        }
    }

    @Transactional
    public void revokeFollow(long community, long staff, long id, String note) {
        var follow=follows.selectById(id);
        if (follow==null || !bills.exists(Wrappers.<FeeBill>lambdaQuery()
                .eq(FeeBill::getId,follow.getBillId()).eq(FeeBill::getCommunityId,community)))
            throw new BusinessException("未找到本小区跟进记录");
        if (follows.update(Wrappers.<FeeFollow>lambdaUpdate().eq(FeeFollow::getId,id)
                .isNull(FeeFollow::getRevokedAt).set(FeeFollow::getRevokedAt,LocalDateTime.now())
                .set(FeeFollow::getRevokedBy,staff).set(FeeFollow::getRevokeReason,reason(note)))!=1)
            throw new BusinessException("登记已撤销，请刷新");
    }
}
