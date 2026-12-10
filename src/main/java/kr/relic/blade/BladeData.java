package kr.relic.blade;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import net.minecraft.network.codec.PacketCodec;
import net.minecraft.network.codec.PacketCodecs;
import net.minecraft.network.RegistryByteBuf;

/**
 * 무기 하나에 붙는 DataComponent ({@code relicblade:blade}). 아이템에 저장되므로 상자에 넣거나
 * 친구에게 건네도 진화 상태와 전투 로그가 함께 간다.
 *
 * <pre>
 * relicblade:blade = {
 *   level: 1,                 // BladeStage.level
 *   xp: 37,                   // 이번 단계에서 쌓은 전투 데이터
 *   log: { swings, whiffs, mashes, hits, crits, kills, hurt, parries, perfect_parries, waves, dashes, absorbs },
 *   ready_announced: false,   // 진화 게이지 100% 대사를 이미 했는가
 *   path: "fury",             // Lv.4 분기 (정해진 뒤에만)
 *   charge: 0,                // Lv.4 속성 흡수 충전 (0~100)
 *   bond: 0,                  // 유대도 (Bond: 0~2000, 단계 5개)
 *   name: ""                  // 모루로 붙여 준 이름 (검이 알아챈 것)
 * }
 * </pre>
 *
 * <p>값을 바꾸는 메서드는 모두 새 객체를 돌려준다 (컴포넌트는 불변이어야 한다).
 * XP 계산과 진화는 {@link BladeProgress} 가 맡는다.
 */
public record BladeData(int level, int xp, CombatLog log, boolean readyAnnounced, Optional<EvolutionPath> path, int charge,
		int bond, String name) {
	public static final BladeData DEFAULT = new BladeData(1, 0, CombatLog.EMPTY, false, Optional.empty(), 0, 0, "");

	public static final Codec<BladeData> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("level", 1).forGetter(BladeData::level),
			Codec.INT.optionalFieldOf("xp", 0).forGetter(BladeData::xp),
			CombatLog.CODEC.optionalFieldOf("log", CombatLog.EMPTY).forGetter(BladeData::log),
			Codec.BOOL.optionalFieldOf("ready_announced", false).forGetter(BladeData::readyAnnounced),
			EvolutionPath.CODEC.optionalFieldOf("path").forGetter(BladeData::path),
			Codec.INT.optionalFieldOf("charge", 0).forGetter(BladeData::charge),
			Codec.INT.optionalFieldOf("bond", 0).forGetter(BladeData::bond),
			Codec.STRING.optionalFieldOf("name", "").forGetter(BladeData::name))
			.apply(i, BladeData::new));

	/** 클라이언트로 보낼 때 (모델·HUD 가 단계와 게이지를 본다) */
	public static final PacketCodec<RegistryByteBuf, BladeData> PACKET_CODEC = PacketCodecs.registryCodec(CODEC);

	public BladeStage stage() {
		return BladeStage.byLevel(level);
	}

	public BladeData withXp(int newXp) {
		return new BladeData(level, Math.max(0, newXp), log, readyAnnounced, path, charge, bond, name);
	}

	public BladeData withLog(CombatLog newLog) {
		return new BladeData(level, xp, newLog, readyAnnounced, path, charge, bond, name);
	}

	public BladeData withReadyAnnounced(boolean announced) {
		return new BladeData(level, xp, log, announced, path, charge, bond, name);
	}

	public BladeData withLevel(int newLevel) {
		return new BladeData(Math.max(1, Math.min(BladeStage.values().length, newLevel)), xp, log, readyAnnounced, path, charge, bond, name);
	}

	public BladeData withPath(EvolutionPath newPath) {
		return new BladeData(level, xp, log, readyAnnounced, Optional.ofNullable(newPath), charge, bond, name);
	}

	public BladeData withCharge(int newCharge) {
		return new BladeData(level, xp, log, readyAnnounced, path, Math.max(0, Math.min(BladeConfig.MAX_CHARGE, newCharge)), bond, name);
	}

	public BladeData withBond(int newBond) {
		return new BladeData(level, xp, log, readyAnnounced, path, charge, Math.max(0, Math.min(Bond.MAX, newBond)), name);
	}

	public BladeData withName(String newName) {
		return new BladeData(level, xp, log, readyAnnounced, path, charge, bond, newName == null ? "" : newName);
	}

	/** 유대 단계 (0 적대 ~ 4 유대) */
	public int bondTier() {
		return Bond.tier(bond);
	}

	/** 대사 화자 이름 (이름을 붙여 줬으면 그 이름) */
	public String speaker() {
		return name.isEmpty() ? "???" : name;
	}

	/** Lv.4 분기 (정해지지 않았으면 지금 로그로 가장 가까운 쪽) */
	public EvolutionPath pathOrLeaning() {
		return path.orElseGet(() -> EvolutionPath.decide(log));
	}

	public BladeData record(CombatLog.Stat stat) {
		return withLog(log.add(stat));
	}

	/** 진화 게이지 (0~1). 마지막 단계나 아직 열리지 않은 단계는 1 에서 멈추지 않고 그대로 0 */
	public float gauge() {
		BladeStage stage = stage();
		if (stage.xpToNext <= 0) {
			return 0.0F;
		}
		return Math.min(1.0F, xp / (float) stage.xpToNext);
	}

	/** 진화할 수 있는가 (게이지 100% + 다음 단계가 열려 있음) */
	public boolean evolutionReady() {
		BladeStage stage = stage();
		return stage.canEvolve() && xp >= stage.xpToNext;
	}
}
