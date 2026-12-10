package restaurant.model;

/**
 * 메뉴 정보
 */
public class MenuItem {
    private final String name; //이름
    private int price; //가격
    private boolean soldOut; //품절여부
    private boolean kitchen;
	//주방 조리가 아닌 메뉴(공기밥, 음료 등)는 홀에서 바로 제공한다.
    //true: 주방에서 조리, false: 홀에서 바로 제공 

    public MenuItem(String name, int price, boolean soldOut, boolean kitchen) {
        this.name = name;
        this.price = price;
        this.soldOut = soldOut;
        this.kitchen = kitchen;
    }
    
    /** JList에 보이는 글자 */
    @Override
    public String toString() {
        return String.format("%s  %,d원%s%s", name, price, kitchen ? "" : "  (홀 제공)", soldOut ? "  [품절]" : "");
    }
    
    public String getName() { return name; }
    public int getPrice() { return price; }
    public boolean isSoldOut() { return soldOut; }
    public boolean isKitchen() { return kitchen; }
    public void setPrice(int price) { this.price = price; }
    public void setSoldOut(boolean soldOut) { this.soldOut = soldOut; }
    public void setKitchen(boolean kitchen) { this.kitchen = kitchen; }
}
