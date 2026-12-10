package kr.relic.registry;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import kr.relic.RelicMod;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.minecraft.entity.player.PlayerEntity;

/** 플레이어에 저장되는 이야기 진행. 죽어도, 다시 접속해도 남는다. */
public final class RelicAttachments {
	/**
	 * spawned: 첫 접속 때 꽂힌 검을 이미 만들어 줬는가 (한 사람에 한 번).
	 * drawn: 발도를 마쳤는가.
	 */
	public record Story(boolean spawned, boolean drawn) {
		public static final Story NEW = new Story(false, false);
		public static final Codec<Story> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.BOOL.optionalFieldOf("spawned", false).forGetter(Story::spawned),
				Codec.BOOL.optionalFieldOf("drawn", false).forGetter(Story::drawn))
				.apply(i, Story::new));
	}

	public static AttachmentType<Story> STORY;

	private RelicAttachments() {
	}

	public static void register() {
		STORY = AttachmentRegistry.<Story>builder().persistent(Story.CODEC).copyOnDeath()
				.buildAndRegister(RelicMod.id("story"));
	}

	public static Story story(PlayerEntity player) {
		return player.getAttachedOrElse(STORY, Story.NEW);
	}

	public static void setStory(PlayerEntity player, Story story) {
		player.setAttached(STORY, story);
	}
}
