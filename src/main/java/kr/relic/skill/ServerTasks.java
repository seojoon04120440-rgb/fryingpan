package kr.relic.skill;

import java.util.ArrayList;
import java.util.List;

import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.server.MinecraftServer;

/** 몇 틱 뒤에 할 일 (피해 처리 중에 다시 피해를 주지 않도록 미룰 때) */
public final class ServerTasks {
	private record Task(long at, Runnable run) {
	}

	private static final List<Task> TASKS = new ArrayList<>();
	private static long now;

	private ServerTasks() {
	}

	public static void register() {
		ServerTickEvents.END_SERVER_TICK.register(ServerTasks::tick);
	}

	public static void later(int ticks, Runnable run) {
		TASKS.add(new Task(now + Math.max(1, ticks), run));
	}

	private static void tick(MinecraftServer server) {
		now = server.getTicks();
		if (TASKS.isEmpty()) {
			return;
		}
		List<Task> due = new ArrayList<>();
		TASKS.removeIf(task -> {
			if (task.at() <= now) {
				due.add(task);
				return true;
			}
			return false;
		});
		for (Task task : due) {
			task.run().run();
		}
	}
}
