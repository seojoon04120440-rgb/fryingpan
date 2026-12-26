package kr.hwando.combat;

/** 플레이어 한 명의 환도 상태. 서버에만 있고 저장하지 않는다(다시 접속하면 가득 찬 상태로 시작). */
public final class HwandoState {
	private float stamina = HwandoConfig.MAX_STAMINA;
	private boolean exhausted;
	private boolean sheathed = true;

	/** 마지막 전투 행동(공격, 방어, 피격) 뒤로 흐른 틱. */
	private int idleTicks;
	/** 마지막으로 스태미나를 쓴 뒤로 흐른 틱. */
	private int restTicks = HwandoConfig.REGEN_DELAY;
	private long lastAttack = Long.MIN_VALUE / 2;

	private float sentStamina = -1.0F;
	private boolean sentExhausted;
	private boolean sentSheathed = true;

	public float stamina() {
		return this.stamina;
	}

	public boolean exhausted() {
		return this.exhausted;
	}

	public boolean sheathed() {
		return this.sheathed;
	}

	void setSheathed(boolean value) {
		this.sheathed = value;
	}

	/** 전투 중임을 표시한다. */
	void touch() {
		this.idleTicks = 0;
	}

	int idleTicks() {
		return this.idleTicks;
	}

	boolean attackReady(long now) {
		return now - this.lastAttack >= HwandoConfig.SERVER_ATTACK_INTERVAL;
	}

	void setLastAttack(long now) {
		this.lastAttack = now;
	}

	/** 스태미나를 쓴다. 이번 소모로 막 탈진했으면 true. */
	boolean spend(float amount) {
		this.restTicks = 0;
		this.stamina = Math.max(0.0F, this.stamina - amount);
		if (this.stamina <= 0.0F && !this.exhausted) {
			this.exhausted = true;
			return true;
		}
		return false;
	}

	void tick(boolean guarding) {
		this.idleTicks++;
		if (!guarding && ++this.restTicks > HwandoConfig.REGEN_DELAY && this.stamina < HwandoConfig.MAX_STAMINA) {
			this.stamina = Math.min(HwandoConfig.MAX_STAMINA, this.stamina + HwandoConfig.REGEN_PER_TICK);
		}
		if (this.exhausted && this.stamina >= HwandoConfig.RECOVER_AT) {
			this.exhausted = false;
		}
	}

	boolean sheathedChanged() {
		return this.sentSheathed != this.sheathed;
	}

	boolean selfChanged(boolean evenTick) {
		return this.sentExhausted != this.exhausted || this.sheathedChanged()
				|| this.sentStamina != this.stamina && (evenTick || this.stamina <= 0.0F || this.stamina >= HwandoConfig.MAX_STAMINA);
	}

	void markSent() {
		this.sentStamina = this.stamina;
		this.sentExhausted = this.exhausted;
		this.sentSheathed = this.sheathed;
	}
}
