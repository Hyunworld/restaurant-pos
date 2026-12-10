package restaurant.manager;

/**
 * 1초마다 식당에 시간이 흘렀음을 알리는 스레드.
 * 주방 화면은 이 알림을 받아 주문별 경과 시간과 지연 표시를 갱신한다.
 *
 * running 값(flag)을 false로 바꾸면 반복문을 빠져나와 스레드가 종료된다.
 */
public class ClockThread extends Thread {
    private final Restaurant restaurant;
    private volatile boolean running = true; //다른 스레드가 값을 바꾸면 바로 반영되도록

    public ClockThread(Restaurant restaurant) {
        this.restaurant = restaurant;
        setDaemon(true); // 프로그램을 끄면 같이 종료
    }

    @Override
    public void run() {
        while (running) {
            try {
                Thread.sleep(1000); //1초
            } catch (InterruptedException e) {
                return; //interrupt()로 깨우면 바로 종료
            }
            restaurant.tick();
        }
    }

    /** 스레드를 멈춘다. */
    public void stopClock() {
        running = false;
        interrupt();
    }
}
