package io.github.fxderico.leatherdyeviewer.client;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import org.jspecify.annotations.Nullable;

/** Runs {@link DyeSolver} off the render thread and remembers the answers. */
final class DyeLookup {
	private static final int CACHE_SIZE = 512;

	private static final ExecutorService EXECUTOR = Executors.newSingleThreadExecutor(task -> {
		Thread thread = new Thread(task, "Leather Dye Viewer solver");
		thread.setDaemon(true);
		thread.setPriority(Thread.MIN_PRIORITY);
		return thread;
	});

	private static final Map<Integer, CompletableFuture<DyeSolver.Solution>> CACHE = new LinkedHashMap<>(64, 0.75F, true) {
		@Override
		protected boolean removeEldestEntry(Map.Entry<Integer, CompletableFuture<DyeSolver.Solution>> eldest) {
			return size() > CACHE_SIZE;
		}
	};

	private DyeLookup() {
	}

	/** Returns null while the answer is still being worked out. */
	static DyeSolver.@Nullable Solution get(int rgb) {
		CompletableFuture<DyeSolver.Solution> future;
		synchronized (CACHE) {
			future = CACHE.computeIfAbsent(rgb & 0xFFFFFF,
				color -> CompletableFuture.supplyAsync(() -> SolverHolder.SOLVER.solve(color), EXECUTOR));
		}
		return future.getNow(null);
	}

	/** Built on first use, on the solver thread. */
	private static final class SolverHolder {
		static final DyeSolver SOLVER = new DyeSolver();
	}
}
