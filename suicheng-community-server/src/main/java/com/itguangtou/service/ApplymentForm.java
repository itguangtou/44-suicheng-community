package com.itguangtou.service;

import cn.hutool.core.util.IdcardUtil;
import com.itguangtou.exception.BusinessException;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.*;

/** 进件图片使用私有编号，执照默认沿用当前门店。 */
public record ApplymentForm(int revision, String subject, Map<String,String> fields, boolean agreed) {
    public static final class FieldError extends BusinessException {
        private final String field;

        FieldError(String field, String message) {
            super(message);
            this.field = field;
        }

        public String field() { return field; }
    }

    private record Rule(String key, String label, String pattern, String hint) {}
    private static final String DATE = "[0-9]{4}-[0-9]{2}-[0-9]{2}";
    private static final String NAME = "[一-龥A-Za-z· ]{1,30}";
    // 按页面顺序检查。只返回预先定义的字段名和提示，不回传证件或账户内容。
    private static final List<Rule> RULES = List.of(
            new Rule("license","营业执照",ShopApplymentImages.NAME,"请重新上传营业执照"),
            new Rule("business","主体全称",".{1,80}","主体全称限80个字符，不能换行"),
            new Rule("credit","统一社会信用代码","[A-Z0-9]{18}","统一社会信用代码应为18位字母或数字"),
            new Rule("address","注册地址",".{1,100}","注册地址限100个字符，不能换行"),
            new Rule("licenseFrom","营业起始日期",DATE,"请重新选择营业起始日期"),
            new Rule("expiry","营业到期日期","长期|"+DATE,"请选择营业到期日期或长期有效"),
            new Rule("front","身份证人像面",ShopApplymentImages.NAME,"请重新上传身份证人像面"),
            new Rule("back","身份证国徽面",ShopApplymentImages.NAME,"请重新上传身份证国徽面"),
            new Rule("owner","证件姓名",NAME,"证件姓名限30个字，仅支持中文、字母、空格和间隔号"),
            new Rule("document","身份证号码","[1-9][0-9]{16}[0-9X]","请输入正确的18位身份证号码"),
            new Rule("validFrom","身份证起始日期",DATE,"请重新选择身份证起始日期"),
            new Rule("valid","身份证到期日期","长期|"+DATE,"请选择身份证到期日期或长期有效"),
            new Rule("bank","开户银行",".{1,40}","开户银行限40个字符，不能换行"),
            new Rule("account","银行账号","[0-9]{8,32}","对公银行账号应为8至32位数字，不能全为0"),
            new Rule("branch","开户支行",".{1,60}","开户支行限60个字符，不能换行"),
            new Rule("same","管理员身份","yes|no","请选择管理员是否为经营者或法定代表人本人"),
            new Rule("admin","管理员姓名",NAME,"管理员姓名限30个字，仅支持中文、字母、空格和间隔号"),
            new Rule("mobile","联系手机","contact|1[3-9][0-9]{9}","请输入正确的11位联系手机号"),
            new Rule("email","联系邮箱","[a-zA-Z0-9_%+.-]{1,64}@[a-zA-Z0-9-]+(?:[.][a-zA-Z0-9-]+)*[.][a-zA-Z]{2,63}","请输入正确的联系邮箱"),
            new Rule("permit","食品经营资质",ShopApplymentImages.NAME,"请重新上传食品经营资质"));

    static FieldError imageError(String key) {
        Rule rule = RULES.stream().filter(r -> r.key().equals(key)).findFirst().orElseThrow();
        return new FieldError(key, rule.hint());
    }

    Map<String,String> checked(boolean submit, boolean permit, LocalDate today) {
        if (!"individual".equals(subject) && !"company".equals(subject)) throw new BusinessException("请选择经营主体");
        if (fields == null) throw new BusinessException("请填写资料");
        if (submit && !agreed) throw new BusinessException("请确认申请须知");
        var data = new HashMap<String,String>();
        var remaining = new HashSet<>(fields.keySet());
        for (Rule rule : RULES) {
            String key = rule.key();
            remaining.remove(key);
            if ("admin".equals(key) && "yes".equals(data.get("same"))) continue;
            String raw = fields.get(key);
            if (raw == null || raw.isBlank()) {
                if (!submit || "license".equals(key) || ("permit".equals(key) && !permit)) continue;
                String action = switch (key) {
                    case "same","licenseFrom","expiry","validFrom","valid" -> "请选择";
                    default -> ShopApplymentImages.SLOTS.contains(key) ? "请上传" : "请填写";
                };
                throw new FieldError(key,action+rule.label());
            }
            String value = raw.strip();
            if ("document".equals(key) || "credit".equals(key)) value = value.toUpperCase(Locale.ROOT);
            if ("account".equals(key)) value = value.replace(" ","");
            if ("account".equals(key) && "individual".equals(subject) &&
                    (!value.matches("[0-9]{16,19}") || value.matches("0+")))
                throw new FieldError(key,"个人银行账号应为16至19位数字，不能全为0");
            if (value.length()>254 || !value.matches(rule.pattern()) || ("account".equals(key) && value.matches("0+")))
                throw new FieldError(key,rule.hint());
            if ("document".equals(key) && !IdcardUtil.isValidCard18(value))
                throw new FieldError(key,"请检查身份证号码中的出生日期和末位校验码");
            data.put(key,value);
        }
        if (!remaining.isEmpty()) throw new BusinessException("收款资料含未识别的字段，请更新小程序后重试");
        if (submit) {
            checkTerm("营业执照","licenseFrom","expiry",data,today);
            checkTerm("身份证","validFrom","valid",data,today);
        }
        return data;
    }

    private static LocalDate date(String key, String value, String label) {
        try {
            return LocalDate.parse(value);
        } catch (DateTimeException e) {
            throw new FieldError(key,label+"无效，请重新选择");
        }
    }

    private static void checkTerm(String name, String startKey, String endKey, Map<String,String> data, LocalDate today) {
        LocalDate from = date(startKey,data.get(startKey),name+"起始日期");
        if (from.isAfter(today)) throw new FieldError(startKey,name+"起始日期不能晚于今天");
        if ("长期".equals(data.get(endKey))) return;
        LocalDate end = date(endKey,data.get(endKey),name+"到期日期");
        if (!end.isAfter(from)) throw new FieldError(endKey,name+"到期日期须晚于起始日期");
        if (end.isBefore(today)) throw new FieldError(endKey,name+"已于"+end+"到期，请更新资料");
    }
}
