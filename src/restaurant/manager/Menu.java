package restaurant.manager;

import restaurant.model.MenuItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 메뉴판 전체 관리 (추가·조회·가격 수정·삭제)
 */
public class Menu {
    //메뉴 이름 -> 메뉴. LinkedHashMap이라 등록한 순서대로 출력된다.
    private final Map<String, MenuItem> items = new LinkedHashMap<>();

    /*
     * loaded 파일에서 불러온 메뉴.
     */
    public Menu(List<MenuItem> loaded) {
        if (loaded != null) {
            for (MenuItem item : loaded) {
                items.put(item.getName(), item);
            }
        }
    }

    /*
     * 이름으로 메뉴 있는지 확인
     * 없는 메뉴면 null을 돌려준다.
     */
    public MenuItem find(String name) {
        return items.get(name);
    }

    /*
     * 메뉴 전체 리턴
     */
    public List<MenuItem> getAll() {
        return new ArrayList<>(items.values());
    }

    /* 새 메뉴 추가 */
    public MenuItem add(String name, int price, boolean kitchen) throws Exception {
        name = checkName(name);
        checkPrice(price);
        if (items.containsKey(name)) {
            throw new Exception("'" + name + "'은(는) 이미 있는 메뉴입니다.");
        }
        MenuItem item = new MenuItem(name, price, false, kitchen);
        items.put(name, item);
        return item;
    }

    /* 메뉴 수정 */
    public void update(String name, int price, boolean kitchen) throws Exception {
        checkPrice(price);
        MenuItem item = getOrThrow(name);
        item.setPrice(price);
        item.setKitchen(kitchen);
    }

    /* 메뉴 제거 */
    public void remove(String name) throws Exception {
        getOrThrow(name);
        items.remove(name);
    }

    /* 품절 설정 */
    public void setSoldOut(String name, boolean soldOut) throws Exception {
        getOrThrow(name).setSoldOut(soldOut);
    }

    /* 존재하는 메뉴인지 확인 */
    private MenuItem getOrThrow(String name) throws Exception {
        MenuItem item = items.get(name);
        if (item == null) {
            throw new Exception("'" + name + "'은(는) 없는 메뉴입니다.");
        }
        return item;
    }

    /*
     * 이름 유효성 검증
     * - 비어있으면 안됨 :  메뉴 구분 불가, 호출 오류 발생
     * - 파일 구분 문자(, : /)가 들어 있으면 안됨 : csv 인식 오류
     */
    private String checkName(String name) throws Exception {
        if (name == null || name.isBlank()) {
            throw new Exception("메뉴 이름을 입력하세요.");
        }
        name = name.trim();
        if (name.contains(",") || name.contains(":") || name.contains("/")) {
            throw new Exception("메뉴 이름에는 , : / 를 쓸 수 없습니다.");
        }
        return name;
    }

    /* 가격 유효성 검증 */
    private void checkPrice(int price) throws Exception {
        if (price <= 0 || price > 1_000_000) {
            throw new Exception("가격은 1원 이상 1,000,000원 이하로 입력하세요.");
        }
    }
}
