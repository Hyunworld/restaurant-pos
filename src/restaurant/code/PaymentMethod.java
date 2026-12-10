package restaurant.code;

/**
 * 결제 수단 코드
 */
public enum PaymentMethod {
    CARD("카드"),
    CASH("현금");

    private final String label;

    PaymentMethod(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** JComboBox에 보이는 글자 */
    @Override
    public String toString() {
        return label;
    }
}
