package vn.edu.iuh.fit.thunderfood.service;

import vn.edu.iuh.fit.thunderfood.dto.OpeningHourDto;
import vn.edu.iuh.fit.thunderfood.enums.BusinessTypeEnum;
import vn.edu.iuh.fit.thunderfood.util.InputNormalizerUtil;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * Quy tắc nghiệp vụ dùng chung cho cả đăng ký quán mới và đề nghị cập nhật hồ sơ quán.
 */
public final class RestaurantProfileRules {

    public static final int MAX_SLOTS_PER_DAY = 3;
    public static final String TAX_CODE_REGEX = "^\\d{10}(-\\d{3})?$";
    private static final String[] DAY_NAMES = {"", "Thứ 2", "Thứ 3", "Thứ 4", "Thứ 5", "Thứ 6", "Thứ 7", "Chủ nhật"};

    private RestaurantProfileRules() {
    }

    /**
     * Đối chiếu tên chủ tài khoản ngân hàng sau chuẩn hóa:
     * - INDIVIDUAL: phải trùng tên người đại diện.
     * - HOUSEHOLD / COMPANY: phải trùng tên người đại diện hoặc tên hộ kinh doanh/doanh nghiệp.
     */
    public static String validateBankAccountHolder(BusinessTypeEnum businessType,
                                                   String repFullName,
                                                   String businessName,
                                                   String bankAccountHolder) {
        String holder = InputNormalizerUtil.foldName(bankAccountHolder);
        if (holder.isEmpty()) {
            return "Vui lòng nhập tên chủ tài khoản";
        }
        String normalizedRep = InputNormalizerUtil.foldName(repFullName);
        boolean matchesRepresentative = !normalizedRep.isEmpty() && holder.equals(normalizedRep);

        String normalizedBusiness = InputNormalizerUtil.foldName(businessName);
        boolean matchesBusiness = businessType != BusinessTypeEnum.INDIVIDUAL
                && !normalizedBusiness.isEmpty()
                && holder.equals(normalizedBusiness);

        if (!matchesRepresentative && !matchesBusiness) {
            return businessType == BusinessTypeEnum.INDIVIDUAL
                    ? "Tên chủ tài khoản phải trùng với tên người đại diện"
                    : "Tên chủ tài khoản phải trùng với tên người đại diện hoặc tên hộ kinh doanh/doanh nghiệp";
        }
        return null;
    }

    /**
     * Kiểm tra lịch mở cửa:
     * - Ít nhất 1 khung giờ, thứ hợp lệ (1..7), đủ giờ mở/đóng.
     * - Giờ đóng cửa phải sau giờ mở cửa.
     * - Mỗi ngày tối đa 3 khung giờ.
     * - Các khung giờ trong cùng ngày không chồng lấn nhau.
     */
    public static String validateOpeningHours(List<OpeningHourDto> hours) {
        if (hours == null || hours.isEmpty()) {
            return "Vui lòng bật ít nhất một ngày mở cửa";
        }
        Map<Integer, List<OpeningHourDto>> byDay = new TreeMap<>();
        for (OpeningHourDto hour : hours) {
            if (hour == null || hour.dayOfWeek() == null || hour.dayOfWeek() < 1 || hour.dayOfWeek() > 7) {
                return "Thứ trong tuần không hợp lệ";
            }
            String dayName = DAY_NAMES[hour.dayOfWeek()];
            if (hour.openTime() == null || hour.closeTime() == null) {
                return dayName + ": vui lòng chọn đủ giờ mở và đóng cửa";
            }
            if (!hour.closeTime().isAfter(hour.openTime())) {
                return dayName + ": giờ đóng cửa phải sau giờ mở cửa";
            }
            byDay.computeIfAbsent(hour.dayOfWeek(), d -> new ArrayList<>()).add(hour);
        }
        for (Map.Entry<Integer, List<OpeningHourDto>> entry : byDay.entrySet()) {
            String dayName = DAY_NAMES[entry.getKey()];
            List<OpeningHourDto> slots = entry.getValue();
            if (slots.size() > MAX_SLOTS_PER_DAY) {
                return dayName + ": tối đa " + MAX_SLOTS_PER_DAY + " khung giờ";
            }
            slots.sort(Comparator.comparing(OpeningHourDto::openTime));
            for (int i = 1; i < slots.size(); i++) {
                if (slots.get(i).openTime().isBefore(slots.get(i - 1).closeTime())) {
                    return dayName + ": các khung giờ bị chồng lên nhau";
                }
            }
        }
        return null;
    }
}
