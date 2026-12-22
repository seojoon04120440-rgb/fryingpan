package com.kinetic_ripper.client.fx;

import com.kinetic_ripper.registry.ModParticles;
import net.fabricmc.fabric.api.client.particle.v1.ParticleFactoryRegistry;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.render.LightmapTextureManager;
import net.minecraft.client.world.ClientWorld;

public final class RipperParticles {
	private RipperParticles() {
	}

	public static void register() {
		ParticleFactoryRegistry registry = ParticleFactoryRegistry.getInstance();
		registry.register(ModParticles.RIPPER_SPARK, sprites -> (type, world, x, y, z, vx, vy, vz) -> new Spark(world, x, y, z, vx, vy, vz, sprites));
		registry.register(ModParticles.SAW_SWIRL, sprites -> (type, world, x, y, z, vx, vy, vz) -> new Swirl(world, x, y, z, vx, vy, vz, sprites));
		registry.register(ModParticles.STEAM_PUFF, sprites -> (type, world, x, y, z, vx, vy, vz) -> new Steam(world, x, y, z, vx, vy, vz, sprites));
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

	/** 빠르게 도는 소용돌이 톱날 자국. */
	private static final class Swirl extends SpriteBillboardParticle {
		private final SpriteProvider sprites;

		Swirl(ClientWorld world, double x, double y, double z, double vx, double vy, double vz, SpriteProvider sprites) {
			super(world, x, y, z);
			this.sprites = sprites;
			setVelocity(vx, vy, vz);
			this.maxAge = 7;
			this.velocityMultiplier = 0.9f;
			this.collidesWithWorld = false;
			this.scale = 0.35f;
			setSpriteForAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			setSpriteForAge(this.sprites);
			this.prevAngle = this.angle;
			this.angle += 0.9f;
			this.scale += 0.09f;
			setAlpha(Math.max(0f, 1f - this.age / (float) this.maxAge));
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
			setAlpha(0.8f);
			setSpriteForAge(sprites);
		}

		@Override
		public void tick() {
			super.tick();
			setSpriteForAge(this.sprites);
			this.scale += 0.022f;
			setAlpha(0.8f * Math.max(0f, 1f - this.age / (float) this.maxAge));
		}

		@Override
		public ParticleTextureSheet getType() {
			return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
		}
	}
}
