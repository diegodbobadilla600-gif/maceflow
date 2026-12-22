package com.maceflow.client;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Predicate;

import net.minecraft.client.Minecraft;

/** Fila simples de passos executados tick a tick. */
public final class Macro {
	/** Um passo: espera 'delay' ticks e roda a ação. Se a ação devolver false, tenta de novo (até 'retries'). */
	private record Step(int delay, int retries, Predicate<Minecraft> action) {}

	private final Deque<Step> steps = new ArrayDeque<>();
	private int wait;
	private int triesLeft = -1;

	public boolean isRunning() {
		return !steps.isEmpty();
	}

	public void clear() {
		steps.clear();
		wait = 0;
		triesLeft = -1;
	}

	public Macro then(int delay, Runnable action) {
		steps.add(new Step(delay, 0, mc -> {
			action.run();
			return true;
		}));
		return this;
	}

	public Macro thenTry(int delay, int retries, Predicate<Minecraft> action) {
		steps.add(new Step(delay, retries, action));
		return this;
	}

	public void tick(Minecraft mc) {
		Step step = steps.peek();
		if (step == null) return;
		if (triesLeft < 0) {
			wait = step.delay();
			triesLeft = step.retries();
		}
		if (wait > 0) {
			wait--;
			return;
		}
		boolean ok = step.action().test(mc);
		if (ok) {
			steps.poll();
			triesLeft = -1;
		} else if (triesLeft > 0) {
			triesLeft--;
			wait = 1;
		} else {
			// não conseguiu: cancela o resto para não deixar a mão no slot errado
			clear();
		}
	}
}
