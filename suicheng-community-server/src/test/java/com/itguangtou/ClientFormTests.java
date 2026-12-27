package com.itguangtou;

import com.itguangtou.controller.CareController.ProfileForm;
import com.itguangtou.controller.CareController.ReadingForm;
import com.itguangtou.controller.CatalogController.ProductForm;
import com.itguangtou.controller.OperationsController.ReviewReply;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;

class ClientFormTests {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void shopProductDoesNotRequireSalesData() {
        var product = json.readValue("""
            {"name":"联调商品","cat":"日用百货","desc":"测试","price":980,
             "spec":"1件","unit":"件","stock":23,"cover":"/test.png"}
            """, ProductForm.class).product();
        assertEquals(23, product.stock());
        assertEquals(0, product.sales());
    }

    @Test
    void replyingToReviewNeedsNoApprovalDecision() {
        var reply = json.readValue("""
            {"note":"已核实"}
            """, ReviewReply.class);
        assertEquals("已核实", reply.note());
    }

    @Test
    void staffProfileFormDoesNotGrantConsent() {
        var profile = json.readValue("""
            {"userId":"1","houseId":"2","name":"联调","birth":"1950-01-02","ability":"自理",
             "emergencyName":"联系人","emergencyPhone":"13800000000","monthLimit":3000,"visitLimit":500}
            """, ProfileForm.class).profile();
        assertFalse(profile.collect());
        assertFalse(profile.share());
        assertEquals(500, profile.visitLimit());
    }

    @Test
    void healthFormAcceptsTextValueWithoutAlertFlag() {
        var reading = json.readValue("""
            {"metric":"心率","value":"88"}
            """, ReadingForm.class);
        assertEquals(88, reading.value().intValueExact());
    }
}
