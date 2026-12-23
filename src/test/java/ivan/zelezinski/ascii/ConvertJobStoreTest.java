package ivan.zelezinski.ascii;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Optional;
import org.junit.jupiter.api.Test;

class ConvertJobStoreTest {

	@Test
	void storeRejectsUploadBytesAboveCap() {
		ConvertJobStore store = new ConvertJobStore();
		byte[] halfCap = new byte[(int) (ConvertJobStore.MAX_STORED_BYTES / 2)];
		store.create(request(halfCap));
		store.create(request(halfCap));
		assertTrue(store.isFull());
		assertThrows(ConvertStoreFullException.class, () -> store.create(request(new byte[] {1})));
	}

	@Test
	void releasedUploadBytesFreeStoreCapacity() {
		ConvertJobStore store = new ConvertJobStore();
		byte[] halfCap = new byte[(int) (ConvertJobStore.MAX_STORED_BYTES / 2)];
		ConvertJob first = store.create(request(halfCap));
		store.create(request(halfCap));
		assertTrue(store.isFull());
		first.releaseUpload();
		assertEquals(0, first.request().bytes().length);
		assertFalse(store.isFull());
		store.create(request(halfCap));
		assertTrue(store.isFull());
	}

	@Test
	void storeRejectsJobAboveCountCap() {
		ConvertJobStore store = new ConvertJobStore();
		for (int i = 0; i < ConvertJobStore.MAX_JOBS; i++) {
			store.create(request(new byte[] {1}));
		}
		assertThrows(ConvertStoreFullException.class, () -> store.create(request(new byte[] {1})));
	}

	private static ConvertJobRequest request(byte[] bytes) {
		return new ConvertJobRequest(
				bytes,
				20,
				Optional.empty(),
				Background.DARK,
				ConvertOptions.legacy(Ramp.SHORT),
				"sheet.jpg");
	}

}
