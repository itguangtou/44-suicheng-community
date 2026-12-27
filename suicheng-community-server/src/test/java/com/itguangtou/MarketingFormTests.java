package com.itguangtou;

import com.itguangtou.controller.MarketingController.PromoForm;
import com.itguangtou.controller.MarketingController.VoucherForm;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class MarketingFormTests {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void miniProgramCanSubmitVoucherWithoutServerStatistics() {
        var form = json.readValue("""
            {"name":"物业券","type":"fee","amount":500,"threshold":1000,"total":2,
             "validDays":15,"perUser":1,"desc":"联调","status":"pending"}
            """, VoucherForm.class);
        var voucher = form.voucher();
        assertEquals(500, voucher.amount());
        assertEquals(0, voucher.issued());
        assertEquals(0, voucher.used());
        assertNull(voucher.reviewer());
    }

    @Test
    void newPromotionDoesNotRequireOrderTotals() {
        var form = json.readValue("""
            {"name":"联调活动","type":"满减","rule":"满80减15","start":"2026-12-27",
             "end":"2027-01-02","scope":"全小区","budget":30000,"status":"pending"}
            """, PromoForm.class);
        var promo = form.promo();
        assertEquals(30000, promo.budget());
        assertEquals(0, promo.orders());
        assertEquals(0, promo.gmv());
        assertEquals(0, promo.saving());
    }
}
