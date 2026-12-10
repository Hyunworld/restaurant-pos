package restaurant;

import restaurant.manager.ClockThread;
import restaurant.manager.Restaurant;
import restaurant.ui.PosFrame;

import javax.swing.SwingUtilities;

/**
 * 프로그램 시작점.
 * 식당 객체를 만들고, 경과 시간을 알려주는 시계 스레드를 시작한 뒤 POS 창과 주방 화면을 띄운다.
 *
 * 창은 SwingUtilities.invokeLater로 이벤트 분배 스레드에서 만든다.
 * main 스레드에서 창을 만드는 동안 이벤트 분배 스레드가 같은 화면(기록 칸 등)을 바꾸면
 * 두 스레드가 서로를 기다리며 멈추는(교착 상태) 문제가 생길 수 있기 때문이다.
 */
public class RestaurantApp {
    public static void main(String[] args) {
        Restaurant restaurant = new Restaurant();
        new ClockThread(restaurant).start();

        SwingUtilities.invokeLater(() -> {
            PosFrame pos = new PosFrame(restaurant);
            pos.showKitchen();
        });
    }
}
