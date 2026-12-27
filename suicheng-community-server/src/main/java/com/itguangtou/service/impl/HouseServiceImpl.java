package com.itguangtou.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.io.FileUtil;
import cn.hutool.core.util.StrUtil;
import cn.hutool.poi.excel.ExcelReader;
import cn.hutool.poi.excel.ExcelUtil;
import cn.hutool.poi.excel.ExcelWriter;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.constant.MessageConstants;
import com.itguangtou.constant.SecurityConstants;
import com.itguangtou.utils.UserContext;
import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.enums.HouseTypeEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.handler.PageResult;
import com.itguangtou.mapper.HouseMapper;
import com.itguangtou.pojo.dto.HouseDto;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.vo.HouseMemberVo;
import com.itguangtou.pojo.vo.HouseVo;
import com.itguangtou.service.HouseService;
import jakarta.servlet.ServletOutputStream;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * 房屋台账服务实现类
 */
@Slf4j
@Service
public class HouseServiceImpl extends ServiceImpl<HouseMapper, House> implements HouseService {

    @Override
    public PageResult<HouseVo> pageHouses(HouseDto dto) {
        Long communityId = dto.getCommunityId() != null ? dto.getCommunityId() : SecurityConstants.DEFAULT_COMMUNITY_ID;
        Page<House> pageParam = new Page<>(dto.getCurrent(), dto.getSize());
        LambdaQueryWrapper<House> wrapper = new LambdaQueryWrapper<House>()
                .eq(House::getCommunityId, communityId)
                .eq(StrUtil.isNotBlank(dto.getBuilding()), House::getBuilding, dto.getBuilding())
                .eq(dto.getAuthStatus() != null, House::getAuthStatus, dto.getAuthStatus())
                .gt(Boolean.TRUE.equals(dto.getOnlyArrears()), House::getArrearsFen, 0L)
                .and(StrUtil.isNotBlank(dto.getKeyword()), w -> w
                        .like(House::getFullRoom, dto.getKeyword().trim())
                        .or().like(House::getOwnerName, dto.getKeyword().trim())
                        .or().like(House::getOwnerPhone, dto.getKeyword().trim()))
                .orderByAsc(House::getBuilding)
                .orderByAsc(House::getUnit)
                .orderByAsc(House::getRoomNo);
        Page<House> result = page(pageParam, wrapper);
        List<HouseVo> records = result.getRecords().stream()
                .map(h -> BeanUtil.copyProperties(h, HouseVo.class))
                .toList();
        return PageResult.of(result.getTotal(), result.getCurrent(), result.getSize(), records);
    }

    @Override
    public List<Map<String, Object>> getTree(Long communityId) {
        Long cid = communityId != null ? communityId : SecurityConstants.DEFAULT_COMMUNITY_ID;
        List<House> all = lambdaQuery()
                .eq(House::getCommunityId, cid)
                .orderByAsc(House::getBuilding)
                .orderByAsc(House::getUnit)
                .orderByAsc(House::getRoomNo)
                .list();

        Map<String, Map<String, List<House>>> grouped = new LinkedHashMap<>();
        for (House house : all) {
            String building = StrUtil.blankToDefault(house.getBuilding(), "未分栋");
            String unit = StrUtil.blankToDefault(house.getUnit(), "1单元");
            grouped.computeIfAbsent(building, k -> new LinkedHashMap<>())
                    .computeIfAbsent(unit, k -> new ArrayList<>())
                    .add(house);
        }

        List<Map<String, Object>> tree = new ArrayList<>();
        for (Map.Entry<String, Map<String, List<House>>> bEntry : grouped.entrySet()) {
            List<Map<String, Object>> unitNodes = new ArrayList<>();
            for (Map.Entry<String, List<House>> uEntry : bEntry.getValue().entrySet()) {
                List<Map<String, Object>> roomNodes = new ArrayList<>();
                for (House h : uEntry.getValue()) {
                    Map<String, Object> room = new LinkedHashMap<>(4);
                    room.put("id", h.getId());
                    room.put("roomNo", h.getRoomNo());
                    room.put("fullRoom", h.getFullRoom());
                    room.put("area", h.getArea());
                    roomNodes.add(room);
                }
                Map<String, Object> unitNode = new LinkedHashMap<>(2);
                unitNode.put("unit", uEntry.getKey());
                unitNode.put("rooms", roomNodes);
                unitNodes.add(unitNode);
            }
            Map<String, Object> buildingNode = new LinkedHashMap<>(2);
            buildingNode.put("building", bEntry.getKey());
            buildingNode.put("units", unitNodes);
            tree.add(buildingNode);
        }
        return tree;
    }

    @Override
    public Map<String, Object> getKpi(Long communityId) {
        Long cid = communityId != null ? communityId : SecurityConstants.DEFAULT_COMMUNITY_ID;
        List<House> all = lambdaQuery().eq(House::getCommunityId, cid).list();
        long approvedCount = all.stream().filter(h -> AuthStatusEnum.APPROVED.equals(h.getAuthStatus())).count();
        long totalArrears = all.stream().mapToLong(h -> h.getArrearsFen() != null ? h.getArrearsFen() : 0L).sum();

        Map<String, Object> kpi = new HashMap<>(4);
        kpi.put("totalCount", all.size());
        kpi.put("approvedCount", approvedCount);
        kpi.put("unverifiedCount", all.size() - approvedCount);
        kpi.put("totalArrearsFen", totalArrears);
        return kpi;
    }

    @Override
    public HouseVo getDetail(Long id) {
        House house = getById(id);
        if (house == null || !UserContext.currentCommunityId().equals(house.getCommunityId())) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        HouseVo vo = BeanUtil.copyProperties(house, HouseVo.class);
        List<HouseMember> members = Db.lambdaQuery(HouseMember.class)
                .eq(HouseMember::getHouseId, id)
                .eq(HouseMember::getAuthStatus, AuthStatusEnum.APPROVED)
                .and(q -> q.isNull(HouseMember::getValidUntil).or().ge(HouseMember::getValidUntil, java.time.LocalDate.now()))
                .orderByDesc(HouseMember::getIsMain)
                .list();
        vo.setMembers(members.stream().map(m -> BeanUtil.copyProperties(m, HouseMemberVo.class)).toList());
        return vo;
    }

    @Override
    public HouseVo saveOrUpdateHouse(HouseDto dto, boolean isCreate) {
        if (!isCreate && dto.getId() == null) {
            throw new BusinessException(MessageConstants.PARAM_ERROR);
        }
        House house = isCreate ? new House() : getById(dto.getId());
        if (house == null || (!isCreate && !UserContext.currentCommunityId().equals(house.getCommunityId()))) {
            throw new BusinessException(MessageConstants.DATA_NOT_EXIST);
        }
        BeanUtil.copyProperties(dto, house, "id", "communityId", "communityName");
        house.setCommunityId(UserContext.currentCommunityId());
        if (StrUtil.isBlank(house.getCommunityName())) {
            house.setCommunityName(resolveCommunityName(house.getCommunityId()));
        }
        if (StrUtil.isBlank(house.getUnit())) {
            house.setUnit("1单元");
        }
        if (house.getHouseType() == null) {
            house.setHouseType(HouseTypeEnum.OWNER);
        }
        if (house.getAuthStatus() == null) {
            house.setAuthStatus(AuthStatusEnum.UNVERIFIED);
        }
        if (house.getArrearsFen() == null) {
            house.setArrearsFen(0L);
        }
        if (StrUtil.isBlank(house.getFullRoom())) {
            house.setFullRoom(house.getCommunityName() + " "
                    + StrUtil.blankToDefault(house.getBuilding(), "")
                    + StrUtil.blankToDefault(house.getUnit(), "")
                    + StrUtil.blankToDefault(house.getRoomNo(), ""));
        }
        saveOrUpdate(house);
        return BeanUtil.copyProperties(house, HouseVo.class);
    }

    @Override
    public List<HouseVo> listMyHouses(Long userId) {
        List<HouseMember> members = Db.lambdaQuery(HouseMember.class)
                .eq(HouseMember::getUserId, userId)
                .eq(HouseMember::getAuthStatus, AuthStatusEnum.APPROVED)
                .and(q -> q.isNull(HouseMember::getValidUntil).or().ge(HouseMember::getValidUntil, java.time.LocalDate.now()))
                .orderByDesc(HouseMember::getIsMain)
                .list();
        if (members.isEmpty()) {
            return Collections.emptyList();
        }
        Map<Long, Boolean> mainMap = members.stream()
                .collect(Collectors.toMap(HouseMember::getHouseId, m -> Boolean.TRUE.equals(m.getIsMain()), (a, b) -> a || b));
        List<Long> houseIds = members.stream().map(HouseMember::getHouseId).distinct().toList();
        return listByIds(houseIds).stream()
                .map(h -> {
                    HouseVo vo = BeanUtil.copyProperties(h, HouseVo.class);
                    vo.setIsMain(mainMap.getOrDefault(h.getId(), false));
                    return vo;
                })
                .toList();
    }

    @Override
    public void exportImportTemplate(HttpServletResponse response) {
        List<Map<String, Object>> rows = new ArrayList<>();
        Map<String, Object> sample = new LinkedHashMap<>();
        sample.put("楼栋", "7栋");
        sample.put("单元", "1单元");
        sample.put("房号", "302室");
        sample.put("建筑面积(㎡)", "108.50");
        sample.put("房屋类型", "业主");
        sample.put("产权人", "示例业主");
        sample.put("联系电话", "13800001111");
        sample.put("当前欠费(元)", "0.00");
        rows.add(sample);

        try (ExcelWriter writer = ExcelUtil.getWriter(true);
             ServletOutputStream out = response.getOutputStream()) {
            writer.write(rows, true);
            String fileName = URLEncoder.encode("房屋台账批量导入模板.xlsx", StandardCharsets.UTF_8);
            response.setContentType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet;charset=utf-8");
            response.setHeader("Content-Disposition", "attachment;filename=" + fileName);
            writer.flush(out, true);
        } catch (IOException e) {
            log.error("导出房屋导入模板失败", e);
            throw new BusinessException("导出导入模板失败");
        }
    }

    @Override
    public Map<String, Object> importExcel(Long communityId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new BusinessException("请选择需要导入的 Excel 文件");
        }
        String ext = StrUtil.blankToDefault(FileUtil.extName(file.getOriginalFilename()), "").toLowerCase();
        if (!"xlsx".equals(ext) && !"xls".equals(ext)) {
            throw new BusinessException("仅支持 .xlsx 或 .xls 格式文件");
        }

        Long cid = communityId != null ? communityId : SecurityConstants.DEFAULT_COMMUNITY_ID;
        String communityName = resolveCommunityName(cid);

        List<Map<String, Object>> rows;
        try (InputStream in = file.getInputStream(); ExcelReader reader = ExcelUtil.getReader(in)) {
            rows = reader.readAll();
        } catch (Exception e) {
            log.error("解析房屋导入Excel失败", e);
            throw new BusinessException("Excel 解析失败，请使用标准模板重新上传");
        }

        Set<String> existingKeys = lambdaQuery().eq(House::getCommunityId, cid).list()
                .stream()
                .map(h -> roomKey(h.getBuilding(), h.getUnit(), h.getRoomNo()))
                .collect(Collectors.toSet());

        List<House> toInsert = new ArrayList<>();
        List<String> errors = new ArrayList<>();
        int skipCount = 0;

        for (int i = 0; i < rows.size(); i++) {
            int rowNum = i + 2;
            Map<String, Object> row = rows.get(i);
            String building = cellStr(row, "楼栋");
            String unit = StrUtil.blankToDefault(cellStr(row, "单元"), "1单元");
            String roomNo = cellStr(row, "房号");
            String areaText = cellStr(row, "建筑面积(㎡)", "建筑面积");
            String typeText = StrUtil.blankToDefault(cellStr(row, "房屋类型"), "业主");
            String ownerName = cellStr(row, "产权人");
            String ownerPhone = cellStr(row, "联系电话");
            String arrearsText = StrUtil.blankToDefault(cellStr(row, "当前欠费(元)", "当前欠费"), "0");

            if (StrUtil.isBlank(building) || StrUtil.isBlank(roomNo) || StrUtil.isBlank(ownerName)) {
                errors.add("第 " + rowNum + " 行：楼栋、房号、产权人为必填项");
                continue;
            }
            String key = roomKey(building, unit, roomNo);
            if (existingKeys.contains(key)) {
                skipCount++;
                continue;
            }
            BigDecimal area;
            try {
                area = StrUtil.isBlank(areaText) ? new BigDecimal("100.00") : new BigDecimal(areaText);
                if (area.compareTo(BigDecimal.ZERO) <= 0) {
                    throw new NumberFormatException();
                }
            } catch (Exception ex) {
                errors.add("第 " + rowNum + " 行：建筑面积格式无效（" + areaText + "）");
                continue;
            }

            long arrearsFen;
            try {
                arrearsFen = new BigDecimal(arrearsText)
                        .multiply(BigDecimal.valueOf(100))
                        .setScale(0, RoundingMode.HALF_UP)
                        .longValue();
            } catch (Exception ex) {
                errors.add("第 " + rowNum + " 行：欠费金额格式无效（" + arrearsText + "）");
                continue;
            }

            House house = new House();
            house.setCommunityId(cid);
            house.setCommunityName(communityName);
            house.setBuilding(building);
            house.setUnit(unit);
            house.setRoomNo(roomNo);
            house.setFullRoom(communityName + " " + building + unit + roomNo);
            house.setArea(area);
            house.setHouseType(parseHouseType(typeText));
            house.setOwnerName(ownerName);
            house.setOwnerPhone(ownerPhone);
            house.setAuthStatus(AuthStatusEnum.UNVERIFIED);
            house.setArrearsFen(Math.max(arrearsFen, 0L));
            toInsert.add(house);
            existingKeys.add(key);
        }

        if (!toInsert.isEmpty()) {
            saveBatch(toInsert);
        }
        log.info("房屋台账Excel导入完成, communityId={}, total={}, success={}, skip={}, fail={}",
                cid, rows.size(), toInsert.size(), skipCount, errors.size());

        Map<String, Object> report = new LinkedHashMap<>(5);
        report.put("total", rows.size());
        report.put("successCount", toInsert.size());
        report.put("skipCount", skipCount);
        report.put("failCount", errors.size());
        report.put("errors", errors);
        return report;
    }

    private String resolveCommunityName(Long communityId) {
        Community community = Db.getById(communityId, Community.class);
        return community != null && StrUtil.isNotBlank(community.getName())
                ? community.getName()
                : SecurityConstants.DEFAULT_COMMUNITY_NAME;
    }

    private static String roomKey(String building, String unit, String roomNo) {
        return StrUtil.blankToDefault(building, "").trim()
                + "|" + StrUtil.blankToDefault(unit, "").trim()
                + "|" + StrUtil.blankToDefault(roomNo, "").trim();
    }

    private static String cellStr(Map<String, Object> row, String... keys) {
        for (String key : keys) {
            Object val = row.get(key);
            if (val != null && StrUtil.isNotBlank(String.valueOf(val))) {
                return String.valueOf(val).trim();
            }
        }
        return "";
    }

    private static HouseTypeEnum parseHouseType(String text) {
        for (HouseTypeEnum type : HouseTypeEnum.values()) {
            if (type.getLabel().equals(text)) {
                return type;
            }
        }
        return HouseTypeEnum.OWNER;
    }
}
