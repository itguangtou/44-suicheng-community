package com.itguangtou.service.impl;

import cn.hutool.core.util.StrUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.toolkit.Db;
import com.baomidou.mybatisplus.spring.service.impl.ServiceImpl;
import com.itguangtou.enums.AuthStatusEnum;
import com.itguangtou.exception.BusinessException;
import com.itguangtou.mapper.AnnouncementCategoryMapper;
import com.itguangtou.mapper.AnnouncementMapper;
import com.itguangtou.mapper.AnnouncementReadMapper;
import com.itguangtou.mapper.AnnouncementRemindMapper;
import com.itguangtou.pojo.dto.NoticeDto;
import com.itguangtou.pojo.entity.Announcement;
import com.itguangtou.pojo.entity.AnnouncementCategory;
import com.itguangtou.pojo.entity.AnnouncementRead;
import com.itguangtou.pojo.entity.AnnouncementRemind;
import com.itguangtou.pojo.entity.Community;
import com.itguangtou.pojo.entity.House;
import com.itguangtou.pojo.entity.HouseMember;
import com.itguangtou.pojo.vo.NoticeVo;
import com.itguangtou.service.NoticeService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

import static com.itguangtou.utils.UserContext.currentCommunityId;
import static com.itguangtou.utils.UserContext.require;
import static com.itguangtou.utils.UserContext.requireMpUserId;

@Slf4j
@Service
@RequiredArgsConstructor
public class NoticeServiceImpl extends ServiceImpl<AnnouncementMapper, Announcement> implements NoticeService {

    private static final String CHANNEL_SMS_MOCK = "sms_mock";
    private static final Pattern MOBILE_PATTERN = Pattern.compile("^1[3-9]\\d{9}$");
    private static final DateTimeFormatter TIME_FMT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private final AnnouncementReadMapper reads;
    private final AnnouncementRemindMapper reminds;
    private final AnnouncementCategoryMapper categories;

    private void requireStaff() {
        var user = require();
        boolean allowed = user.can("notice");
        if (!allowed || user.getCommunityId() == null) {
            throw new BusinessException("无权管理公告");
        }
    }

    private String resolveServicePhone(long communityId) {
        Community community = Db.lambdaQuery(Community.class)
                .select(Community::getManagerPhone)
                .eq(Community::getId, communityId)
                .one();
        return community != null ? StrUtil.blankToDefault(community.getManagerPhone(), "") : "";
    }

    private List<House> loadActiveHouses(long communityId) {
        return Db.lambdaQuery(House.class)
                .select(House::getId, House::getOwnerPhone)
                .eq(House::getCommunityId, communityId)
                .list();
    }

    private List<HouseMember> loadApprovedMembers(long communityId) {
        return Db.lambdaQuery(HouseMember.class)
                .select(HouseMember::getHouseId, HouseMember::getUserId, HouseMember::getPhone)
                .eq(HouseMember::getCommunityId, communityId)
                .eq(HouseMember::getAuthStatus, AuthStatusEnum.APPROVED)
                .list();
    }

    private Map<Long, Set<Long>> buildUserToHouses(Set<Long> validHouseIds, List<HouseMember> approvedMembers) {
        Map<Long, Set<Long>> map = new HashMap<>();
        for (HouseMember member : approvedMembers) {
            if (member.getUserId() == null || member.getHouseId() == null || !validHouseIds.contains(member.getHouseId())) {
                continue;
            }
            map.computeIfAbsent(member.getUserId(), k -> new HashSet<>()).add(member.getHouseId());
        }
        return map;
    }

    private Set<Long> resolveReadHouseIds(List<AnnouncementRead> readRecords, Map<Long, Set<Long>> userToHouses) {
        Set<Long> houseIds = new HashSet<>();
        for (AnnouncementRead r : readRecords) {
            Set<Long> owned = userToHouses.get(r.getUserId());
            if (owned != null) {
                houseIds.addAll(owned);
            }
        }
        return houseIds;
    }

    private String maskPhone(String phone) {
        if (phone == null || !MOBILE_PATTERN.matcher(phone).matches()) {
            return "";
        }
        return phone.substring(0, 3) + "****" + phone.substring(7);
    }

    private NoticeRemindVo toRemindVo(AnnouncementRemind r) {
        return new NoticeRemindVo(
                r.getId() != null ? r.getId().toString() : "",
                r.getNoticeId() != null ? r.getNoticeId().toString() : "",
                StrUtil.blankToDefault(r.getChannel(), CHANNEL_SMS_MOCK),
                r.getTargetHouses() != null ? r.getTargetHouses() : 0,
                r.getSentCount() != null ? r.getSentCount() : 0,
                r.getSkippedCount() != null ? r.getSkippedCount() : 0,
                StrUtil.blankToDefault(r.getOperatorName(), ""),
                StrUtil.blankToDefault(r.getNote(), ""),
                StrUtil.blankToDefault(r.getCreatedAt(), ""),
                CHANNEL_SMS_MOCK.equals(r.getChannel())
        );
    }

    @Override
    public List<PublicNotice> publicNotices(long community) {
        String servicePhone = resolveServicePhone(community);
        return lambdaQuery().eq(Announcement::getCommunityId, community)
                .eq(Announcement::getActive, true)
                .orderByDesc(Announcement::getPinned, Announcement::getId).list().stream()
                .map(n -> new PublicNotice(n.getId().toString(), n.getTitle(), n.getCategory(),
                        n.getContent(), n.getPinned(), n.getCreatedAt(), servicePhone)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoticeVo> listNotices() {
        long community = currentCommunityId();
        var notices = lambdaQuery().eq(Announcement::getCommunityId, community)
                .eq(Announcement::getActive, true)
                .orderByDesc(Announcement::getPinned, Announcement::getCreatedAt, Announcement::getId).list();
        if (notices.isEmpty()) {
            return List.of();
        }
        List<Long> noticeIds = notices.stream().map(Announcement::getId).toList();
        String servicePhone = resolveServicePhone(community);

        // 按设计稿口径：已读户数 / 总户数（同户多位成员已读去重计 1 户）
        List<House> activeHouses = loadActiveHouses(community);
        Set<Long> validHouseIds = activeHouses.stream().map(House::getId).collect(Collectors.toSet());
        int totalHouses = validHouseIds.size();

        Map<Long, Set<Long>> userToHouses = validHouseIds.isEmpty()
                ? Map.of()
                : buildUserToHouses(validHouseIds, loadApprovedMembers(community));

        Map<Long, List<AnnouncementRead>> readsByNotice = reads.selectList(
                Wrappers.<AnnouncementRead>lambdaQuery()
                        .select(AnnouncementRead::getNoticeId, AnnouncementRead::getUserId)
                        .in(AnnouncementRead::getNoticeId, noticeIds)
        ).stream().collect(Collectors.groupingBy(AnnouncementRead::getNoticeId));

        Map<Long, List<AnnouncementRemind>> remindsByNotice = reminds.selectList(
                Wrappers.<AnnouncementRemind>lambdaQuery()
                        .eq(AnnouncementRemind::getCommunityId, community)
                        .in(AnnouncementRemind::getNoticeId, noticeIds)
                        .orderByDesc(AnnouncementRemind::getCreatedAt, AnnouncementRemind::getId)
        ).stream().collect(Collectors.groupingBy(AnnouncementRemind::getNoticeId));

        return notices.stream().map(n -> {
            List<AnnouncementRead> noticeReads = readsByNotice.getOrDefault(n.getId(), List.of());
            int readHouses = validHouseIds.isEmpty() ? 0 : resolveReadHouseIds(noticeReads, userToHouses).size();
            List<AnnouncementRemind> noticeReminds = remindsByNotice.getOrDefault(n.getId(), List.of());
            String lastRemindTime = noticeReminds.isEmpty() ? null : noticeReminds.get(0).getCreatedAt();
            return new NoticeVo(
                    n.getId().toString(),
                    n.getTitle(),
                    n.getCategory(),
                    n.getContent(),
                    Boolean.TRUE.equals(n.getPinned()),
                    n.getCreatedAt(),
                    readHouses,
                    totalHouses,
                    servicePhone,
                    noticeReminds.size(),
                    lastRemindTime
            );
        }).toList();
    }

    @Override
    public void publish(NoticeDto notice) {
        requireStaff();
        if (notice.title() == null || notice.title().isBlank() || notice.title().length() > 100
                || notice.content() == null || notice.content().isBlank() || notice.content().length() > 5000
                || notice.type() == null || notice.type().isBlank() || notice.type().length() > 30) {
            throw new BusinessException("请核对标题、类型和正文");
        }
        Announcement item = new Announcement();
        item.setTitle(notice.title().trim());
        item.setCategory(notice.type().trim());
        item.setContent(notice.content().trim());
        item.setPinned(notice.top());
        if (notice.id() == null || notice.id().isBlank()) {
            item.setCommunityId(currentCommunityId());
            item.setAuthor(require().getUserId());
            save(item);
            return;
        }
        long id;
        try {
            id = Long.parseLong(notice.id());
        } catch (NumberFormatException e) {
            throw new BusinessException("公告不存在");
        }
        if (!lambdaUpdate().eq(Announcement::getCommunityId, currentCommunityId())
                .eq(Announcement::getActive, true).eq(Announcement::getId, id).update(item)) {
            throw new BusinessException("公告不存在");
        }
    }

    @Override
    public void withdraw(long id) {
        requireStaff();
        if (!lambdaUpdate().eq(Announcement::getCommunityId, currentCommunityId())
                .eq(Announcement::getActive, true).eq(Announcement::getId, id)
                .set(Announcement::getActive, false).update()) {
            throw new BusinessException("公告已下架或不存在");
        }
    }

    @Override
    @Transactional
    public void markRead(long id) {
        long user = requireMpUserId();
        // 锁定公告，串行处理重复已读请求和下架操作。
        if (lambdaQuery().select(Announcement::getId).eq(Announcement::getId, id)
                .eq(Announcement::getCommunityId, currentCommunityId())
                .eq(Announcement::getActive, true).last("FOR UPDATE").one() == null) {
            throw new BusinessException("公告不存在");
        }
        AnnouncementRead read = new AnnouncementRead();
        read.setNoticeId(id);
        read.setUserId(user);
        if (!reads.exists(Wrappers.lambdaQuery(read))) {
            reads.insert(read);
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NoticeRemindVo remind(long id, String note) {
        requireStaff();
        var actor = require();
        long community = currentCommunityId();
        Announcement notice = lambdaQuery()
                .eq(Announcement::getId, id)
                .eq(Announcement::getCommunityId, community)
                .eq(Announcement::getActive, true)
                .one();
        if (notice == null) {
            throw new BusinessException("公告不存在或已下架");
        }
        String cleanNote = StrUtil.trimToEmpty(note);
        if (cleanNote.length() > 200) {
            throw new BusinessException("提醒说明最多 200 字");
        }

        List<House> activeHouses = loadActiveHouses(community);
        Set<Long> validHouseIds = activeHouses.stream().map(House::getId).collect(Collectors.toSet());
        List<HouseMember> approvedMembers = validHouseIds.isEmpty() ? List.of() : loadApprovedMembers(community);
        Map<Long, Set<Long>> userToHouses = buildUserToHouses(validHouseIds, approvedMembers);

        List<AnnouncementRead> noticeReads = reads.selectList(
                Wrappers.<AnnouncementRead>lambdaQuery()
                        .select(AnnouncementRead::getNoticeId, AnnouncementRead::getUserId)
                        .eq(AnnouncementRead::getNoticeId, id)
        );
        Set<Long> readHouseIds = resolveReadHouseIds(noticeReads, userToHouses);

        List<House> unreadHouses = activeHouses.stream()
                .filter(h -> !readHouseIds.contains(h.getId()))
                .toList();
        if (unreadHouses.isEmpty()) {
            throw new BusinessException("本小区所有在册房屋均已阅读，无需二次提醒");
        }

        Map<Long, List<String>> memberPhonesByHouse = new HashMap<>();
        for (HouseMember member : approvedMembers) {
            String phone = StrUtil.trimToEmpty(member.getPhone());
            if (member.getHouseId() != null && MOBILE_PATTERN.matcher(phone).matches()) {
                memberPhonesByHouse.computeIfAbsent(member.getHouseId(), k -> new ArrayList<>()).add(phone);
            }
        }

        Set<String> targetPhones = new LinkedHashSet<>();
        int skippedCount = 0;
        for (House house : unreadHouses) {
            List<String> phones = memberPhonesByHouse.getOrDefault(house.getId(), List.of());
            if (!phones.isEmpty()) {
                targetPhones.addAll(phones);
            } else {
                String ownerPhone = StrUtil.trimToEmpty(house.getOwnerPhone());
                if (MOBILE_PATTERN.matcher(ownerPhone).matches()) {
                    targetPhones.add(ownerPhone);
                } else {
                    skippedCount++;
                }
            }
        }

        // 当前短信通道审核中，先执行模拟短信推送并落库审计；正式通道过审后替换此处调用真实 SmsClient
        String maskedSample = targetPhones.stream().limit(5).map(this::maskPhone).collect(Collectors.joining(","));
        log.info("[模拟短信推送] 公告二次提醒, communityId={}, noticeId={}, title={}, unreadHouses={}, sentPhones={}, skippedHouses={}, sample=[{}]",
                community, id, notice.getTitle(), unreadHouses.size(), targetPhones.size(), skippedCount, maskedSample);

        AnnouncementRemind record = new AnnouncementRemind();
        record.setCommunityId(community);
        record.setNoticeId(id);
        record.setOperatorId(actor.getUserId());
        record.setOperatorName(StrUtil.blankToDefault(actor.getDisplayName(), "物业工作人员"));
        record.setChannel(CHANNEL_SMS_MOCK);
        record.setTargetHouses(unreadHouses.size());
        record.setSentCount(targetPhones.size());
        record.setSkippedCount(skippedCount);
        record.setNote(cleanNote.isEmpty() ? "未读户短信二次提醒（模拟通道）" : cleanNote);
        record.setCreatedAt(LocalDateTime.now().format(TIME_FMT));
        reminds.insert(record);
        return toRemindVo(record);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoticeRemindVo> listReminds(long id) {
        requireStaff();
        long community = currentCommunityId();
        Announcement notice = lambdaQuery()
                .select(Announcement::getId)
                .eq(Announcement::getId, id)
                .eq(Announcement::getCommunityId, community)
                .one();
        if (notice == null) {
            throw new BusinessException("公告不存在");
        }
        return reminds.selectList(
                Wrappers.<AnnouncementRemind>lambdaQuery()
                        .eq(AnnouncementRemind::getCommunityId, community)
                        .eq(AnnouncementRemind::getNoticeId, id)
                        .orderByDesc(AnnouncementRemind::getId)
                        .last("LIMIT 50")
        ).stream().map(this::toRemindVo).toList();
    }

    private NoticeCategoryVo toCategoryVo(AnnouncementCategory cat, Map<String, Long> countMap) {
        int count = countMap.getOrDefault(cat.getName(), 0L).intValue();
        return new NoticeCategoryVo(
                cat.getId() != null ? cat.getId().toString() : "",
                cat.getName(),
                cat.getSortOrder() != null ? cat.getSortOrder() : 0,
                cat.getStatus() != null && cat.getStatus() == 1,
                Boolean.TRUE.equals(cat.getIsPublic()),
                count
        );
    }

    private Map<String, Long> countActiveNoticesByCategory(long communityId) {
        return lambdaQuery()
                .select(Announcement::getCategory)
                .eq(Announcement::getCommunityId, communityId)
                .eq(Announcement::getActive, true)
                .list()
                .stream()
                .filter(n -> StrUtil.isNotBlank(n.getCategory()))
                .collect(Collectors.groupingBy(Announcement::getCategory, Collectors.counting()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoticeCategoryVo> listCategories(boolean includeDisabled) {
        long community = currentCommunityId();
        var query = Wrappers.<AnnouncementCategory>lambdaQuery()
                .eq(AnnouncementCategory::getCommunityId, community)
                .orderByAsc(AnnouncementCategory::getSortOrder, AnnouncementCategory::getId);
        if (!includeDisabled) {
            query.eq(AnnouncementCategory::getStatus, 1);
        }
        List<AnnouncementCategory> rows = categories.selectList(query);
        Map<String, Long> countMap = rows.isEmpty() ? Map.of() : countActiveNoticesByCategory(community);
        return rows.stream().map(c -> toCategoryVo(c, countMap)).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NoticeCategoryVo> publicCategories(long community) {
        List<AnnouncementCategory> rows = categories.selectList(
                Wrappers.<AnnouncementCategory>lambdaQuery()
                        .eq(AnnouncementCategory::getCommunityId, community)
                        .eq(AnnouncementCategory::getStatus, 1)
                        .orderByAsc(AnnouncementCategory::getSortOrder, AnnouncementCategory::getId)
        );
        return rows.stream().map(c -> toCategoryVo(c, Map.of())).toList();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public NoticeCategoryVo saveCategory(NoticeCategoryDto dto) {
        requireStaff();
        long community = currentCommunityId();
        String name = dto != null ? StrUtil.trimToEmpty(dto.name()) : "";
        if (name.isEmpty() || name.length() > 30) {
            throw new BusinessException("分类名称长度需在 1 至 30 字之间");
        }
        int sortOrder = dto.sortOrder() != null ? dto.sortOrder() : 0;
        int status = dto.enabled() == null || dto.enabled() ? 1 : 0;
        boolean isPublic = true;

        if (StrUtil.isBlank(dto.id())) {
            boolean dup = categories.exists(Wrappers.<AnnouncementCategory>lambdaQuery()
                    .eq(AnnouncementCategory::getCommunityId, community)
                    .eq(AnnouncementCategory::getName, name));
            if (dup) {
                throw new BusinessException("该公告分类已存在");
            }
            AnnouncementCategory entity = new AnnouncementCategory();
            entity.setCommunityId(community);
            entity.setName(name);
            entity.setSortOrder(sortOrder);
            entity.setStatus(status);
            entity.setIsPublic(isPublic);
            categories.insert(entity);
            log.info("新增公告分类, communityId={}, name={}, isPublic={}", community, name, isPublic);
            return toCategoryVo(entity, Map.of());
        }

        long id;
        try {
            id = Long.parseLong(dto.id());
        } catch (NumberFormatException e) {
            throw new BusinessException("公告分类不存在");
        }
        AnnouncementCategory existing = categories.selectOne(Wrappers.<AnnouncementCategory>lambdaQuery()
                .eq(AnnouncementCategory::getId, id)
                .eq(AnnouncementCategory::getCommunityId, community));
        if (existing == null) {
            throw new BusinessException("公告分类不存在");
        }
        boolean dup = categories.exists(Wrappers.<AnnouncementCategory>lambdaQuery()
                .eq(AnnouncementCategory::getCommunityId, community)
                .eq(AnnouncementCategory::getName, name)
                .ne(AnnouncementCategory::getId, id));
        if (dup) {
            throw new BusinessException("该公告分类名称已存在");
        }

        String oldName = existing.getName();
        existing.setName(name);
        existing.setSortOrder(sortOrder);
        existing.setStatus(status);
        existing.setIsPublic(isPublic);
        categories.updateById(existing);

        if (!oldName.equals(name)) {
            lambdaUpdate()
                    .eq(Announcement::getCommunityId, community)
                    .eq(Announcement::getCategory, oldName)
                    .set(Announcement::getCategory, name)
                    .update();
        }
        log.info("编辑公告分类, communityId={}, id={}, oldName={}, newName={}", community, id, oldName, name);
        return toCategoryVo(existing, countActiveNoticesByCategory(community));
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void toggleCategoryStatus(long id, boolean enabled) {
        requireStaff();
        long community = currentCommunityId();
        int changed = categories.update(Wrappers.<AnnouncementCategory>lambdaUpdate()
                .eq(AnnouncementCategory::getId, id)
                .eq(AnnouncementCategory::getCommunityId, community)
                .set(AnnouncementCategory::getStatus, enabled ? 1 : 0));
        if (changed != 1) {
            throw new BusinessException("公告分类不存在");
        }
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void deleteCategory(long id) {
        requireStaff();
        long community = currentCommunityId();
        AnnouncementCategory existing = categories.selectOne(Wrappers.<AnnouncementCategory>lambdaQuery()
                .eq(AnnouncementCategory::getId, id)
                .eq(AnnouncementCategory::getCommunityId, community));
        if (existing == null) {
            throw new BusinessException("公告分类不存在");
        }
        long activeCount = lambdaQuery()
                .eq(Announcement::getCommunityId, community)
                .eq(Announcement::getActive, true)
                .eq(Announcement::getCategory, existing.getName())
                .count();
        if (activeCount > 0) {
            throw new BusinessException("该分类下仍有在架公告，请先调整分类或下架后再删除");
        }
        categories.deleteById(id);
        log.info("删除公告分类, communityId={}, id={}, name={}", community, id, existing.getName());
    }
}
