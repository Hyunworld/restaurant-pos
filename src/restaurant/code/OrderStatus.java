package restaurant.code;

/**
 * 주문 상태 코드
 * 접수 → 조리 중 → 서빙 대기 → 서빙 완료 → 결제 완료
 */
public enum OrderStatus {
    RECEIVED("접수"),
    COOKING("조리 중"),
    READY("서빙 대기"),
    SERVED("서빙 완료"),
    PAID("결제 완료");

    private final String label;

    OrderStatus(String label) {
        this.label = label;
    }

    /** 화면에 보여줄 한글 이름 */
    public String getLabel() {
        return label;
    }
}
