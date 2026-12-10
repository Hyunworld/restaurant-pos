package restaurant.model;

import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * 영업 한 번(영업 개시 ~ 영업 마감)의 정보.
 */
public class BusinessDay {
    private final LocalDateTime openedAt; //영업 개시 시간, 영업일 = 개시한 날짜
    private int cancelCount;   //이번 영업 중 취소된 주문 수

    public BusinessDay(LocalDateTime openedAt, int cancelCount) {
        this.openedAt = openedAt;
        this.cancelCount = cancelCount;
    }

    public LocalDateTime getOpenedAt() { return openedAt; }
    public int getCancelCount() { return cancelCount; }
    public LocalDate getBusinessDate() { return openedAt.toLocalDate(); }

    public void addCancel() {
        cancelCount++;
    }
}
