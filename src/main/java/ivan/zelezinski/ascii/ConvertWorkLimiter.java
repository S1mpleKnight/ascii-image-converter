package ivan.zelezinski.ascii;

import java.util.concurrent.locks.ReentrantLock;
import org.springframework.stereotype.Component;

@Component
public class ConvertWorkLimiter {

	private final ReentrantLock lock = new ReentrantLock();

	boolean tryAcquire() {
		return lock.tryLock();
	}

	void acquire() {
		lock.lock();
	}

	void release() {
		lock.unlock();
	}

	boolean isBusy() {
		return lock.isLocked();
	}

}
