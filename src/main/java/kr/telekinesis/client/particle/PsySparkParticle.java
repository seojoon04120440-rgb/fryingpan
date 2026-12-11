package kr.telekinesis.client.particle;

import net.minecraft.client.particle.Particle;
import net.minecraft.client.particle.ParticleFactory;
import net.minecraft.client.particle.ParticleTextureSheet;
import net.minecraft.client.particle.SpriteBillboardParticle;
import net.minecraft.client.particle.SpriteProvider;
import net.minecraft.client.world.ClientWorld;
import net.minecraft.particle.DefaultParticleType;
import net.minecraft.util.math.MathHelper;

/** 보라~라벤더 발광 스파크. 바닐라 불꽃놀이 spark 스프라이트를 색칠해서 쓴다. */
public class PsySparkParticle extends SpriteBillboardParticle {
	private final SpriteProvider sprites;
	private final float baseScale;

	protected PsySparkParticle(ClientWorld world, double x, double y, double z,
							   double vx, double vy, double vz, SpriteProvider sprites) {
		super(world, x, y, z, vx, vy, vz);
		this.velocityX = vx + (random.nextFloat() - 0.5f) * 0.02f;
		this.velocityY = vy + (random.nextFloat() - 0.5f) * 0.02f;
		this.velocityZ = vz + (random.nextFloat() - 0.5f) * 0.02f;
		this.sprites = sprites;
		this.maxAge = 10 + random.nextInt(14);
		this.baseScale = 0.09f + random.nextFloat() * 0.07f;
		this.scale = baseScale;
		this.gravityStrength = -0.01f;
		this.velocityMultiplier = 0.88f;
		this.collidesWithWorld = false;
		float k = random.nextFloat();
		this.red = MathHelper.lerp(k, 0.60f, 0.95f);
		this.green = MathHelper.lerp(k, 0.26f, 0.80f);
		this.blue = 1.0f;
		this.setSpriteForAge(sprites);
	}

	@Override
	public void tick() {
		super.tick();
		this.setSpriteForAge(sprites);
		float life = (float) this.age / this.maxAge;
		this.alpha = 1.0f - life * life;
		this.scale = baseScale * (1.0f - life * 0.6f);
	}

	@Override
	public ParticleTextureSheet getType() {
		return ParticleTextureSheet.PARTICLE_SHEET_TRANSLUCENT;
	}

	@Override
	public int getBrightness(float tint) {
		return 0xF000F0; // 최대 밝기 (발광)
	}

	public static class Factory implements ParticleFactory<DefaultParticleType> {
		private final SpriteProvider sprites;

		public Factory(SpriteProvider sprites) {
			this.sprites = sprites;
		}

		@Override
		public Particle createParticle(DefaultParticleType type, ClientWorld world, double x, double y, double z,
									   double vx, double vy, double vz) {
			return new PsySparkParticle(world, x, y, z, vx, vy, vz, sprites);
		}
	}
}
