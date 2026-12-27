package com.itguangtou.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.FeeBillMapper;
import com.itguangtou.mapper.FeeReceiptMapper;
import com.itguangtou.pojo.entity.FeeBill;
import com.itguangtou.pojo.entity.FeeReceipt;
import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.stream.Collectors;

@Service
@Profile("dev & !prod")
@RequiredArgsConstructor
public class DevFeeReversalService {
    private final com.itguangtou.mapper.SimulationQueryMapper sim;
    private final FeeBillMapper bills;
    private final FeeReceiptMapper receipts;

    @Transactional
    public void reverse(long community, long staff, String number, String reason) {
        if (number==null || !number.startsWith("SIM-")) throw new BusinessException("仅能撤销模拟收据");
        var rows=bills.selectList(Wrappers.<FeeBill>lambdaQuery().eq(FeeBill::getReceiptNo,number)
                .orderByAsc(FeeBill::getId).last("FOR UPDATE"));
        var receipt=receipts.selectOne(Wrappers.<FeeReceipt>lambdaQuery()
                .eq(FeeReceipt::getReceiptNo,number).isNull(FeeReceipt::getReversedAt).last("FOR UPDATE"));
        Long discount=sim.saved(number);
        if (receipt==null || rows.isEmpty() || !"模拟支付".equals(receipt.getMethod())
                || !receipt.getChannelId().startsWith("SIM:") || !number.equals(receipt.getReceiptNo())
                || rows.stream().anyMatch(b -> b.getCommunityId()!=community || b.getActive()==null)
                || rows.stream().mapToLong(FeeBill::getAmount).sum()!=receipt.getAmount()+(discount==null?0:discount))
            throw new BusinessException("模拟收据不可撤销，请刷新");
        if(discount!=null && sim.undo(sim.redeemed(number),number.substring(4))!=1)
            throw new BusinessException("请核对物业券使用记录");
        sim.reversal(number,community);
        String lines=rows.stream().map(b -> b.getId()+":"+b.getAmount()).collect(Collectors.joining(","));
        // 保留原渠道号和明细快照，同时释放模拟支付幂等键。
        if (receipts.update(Wrappers.<FeeReceipt>lambdaUpdate().eq(FeeReceipt::getReceiptNo,number)
                .set(FeeReceipt::getChannelId,"REV:"+number)
                .set(FeeReceipt::getReversedLines,receipt.getChannelId()+"|"+lines)
                .set(FeeReceipt::getReversedAt,LocalDateTime.now()).set(FeeReceipt::getReversedBy,staff)
                .set(FeeReceipt::getReverseReason,FeeAdminService.reason(reason)))!=1 ||
            bills.update(Wrappers.<FeeBill>lambdaUpdate().eq(FeeBill::getReceiptNo,number)
                .eq(FeeBill::getCommunityId,community).set(FeeBill::getReceiptNo,null))!=rows.size())
            throw new BusinessException("收据已变化，撤销失败");
    }
}
