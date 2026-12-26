package com.forearm_saw_gauntlet.client.fx;

import com.forearm_saw_gauntlet.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.Vec3d;

public final class GauntletParticles {
	private GauntletParticles() {
	}

	public static void register() {
		ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
		registry.register(ModParticles.SAW_SPARK, sprites -> (type, world, x, y, z, vx, vy, vz) -> new Spark(world, x, y, z, vx, vy, vz, sprites));
		registry.register(ModParticles.STEAM_PUFF, sprites -> (type, world, x, y, z, vx, vy, vz) -> new Steam(world, x, y, z, vx, vy, vz, sprites));
	}

	/** 카메라 가까이에서 시야를 가리지 않게 옅어지는 정도. */
	private static float clear(double x, double y, double z) {
		double distance = MinecraftClient.getInstance().gameRenderer.getCamera().getPos().distanceTo(new Vec3d(x, y, z));
		return (float) MathHelper.clamp((distance - 0.8) / 1.4, 0, 1);
	}

	/** 쇳가루 불꽃: 튀어 오르고 떨어지며 붉게 식는다. */
	private static final class Spark extends SpriteBillboardParticle {
		private final float size;

		Spark(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
			super(world, x, y, z);
			setVelocity(vx, vy, vz);
			this.maxAge = 9 + this.random.nextInt(12);
			this.gravityStrength = 0.9f;
			this.velocityMultiplier = 0.93f;
			this.size = 0.07f + this.random.nextFloat() * 0.08f;
			this.scale = this.size;
			this.angle = this.random.nextFloat() * 6.28f;
			this.prevAngle = this.angle;
			setSprite(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			float t = this.age / (float) this.maxAge;
			this.scale = this.size * (1f - t * 0.8f);
			setColor(1f, 1f - t * 0.55f, 1f - t * 0.9f);
			setAlpha(clear(this.x, this.y, this.z));
			this.prevAngle = this.angle;
			this.angle += 0.35f;
		}

		@Override
		public int getBrightness(float tint) {
			return LightmapTextureManager.MAX_LIGHT_COORDINATE;
		}

		@Override
		public ParticleTextureSheet getType() {
			return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
		}
	}

	/** 압력이 빠지며 퍼지는 증기. */
	private static final class Steam extends SpriteBillboardParticle {
		private final SpriteProvider sprites;

		Steam(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
			super(world, x, y, z);
			this.sprites = sprites;
			setVelocity(vx, vy, vz);
			this.maxAge = 14 + this.random.nextInt(12);
			this.gravityStrength = -0.05f;
			this.velocityMultiplier = 0.86f;
			this.scale = 0.22f + this.random.nextFloat() * 0.18f;
			this.angle = this.random.nextFloat() * 6.28f;
			this.prevAngle = this.angle;
			setAlpha(0f);
			setSpriteForAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			setSpriteForAge(this.sprites);
			this.scale += 0.02f;
			setAlpha(0.5f * Math.max(0f, 1f - this.age / (float) this.maxAge) * clear(this.x, this.y, this.z));
		}

		@Override
		public ParticleTextureSheet getType() {
			return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
		}
	}
}
