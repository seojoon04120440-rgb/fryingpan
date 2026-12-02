package kr.fryingpan.motion;

import java.util.Objects;

/**
 * 동작이 시작되거나, 끼어들거나, 끝나는 순간에 자세가 툭 튀지 않게 직전 자세에서 이어 준다.
 * 매 프레임 지금 동작의 목표 자세를 넣으면 실제로 그릴 자세를 돌려준다.
 */
public final class PoseBlender {
	/** 동작이 시작되거나 바뀔 때. 반응이 늦게 느껴지지 않도록 짧게 */
	public static final long IN_MS = 70L;
	/** 평소 자세로 돌아갈 때 */
	public static final long OUT_MS = 160L;
	/** 이보다 오래 안 그렸으면 이전 자세는 버린다. */
	public static final long STALE_MS = 250L;

	private Object subject;
	private Object motion;
	private float[] last;
	private float[] from;
	private long start;
	private long length;
	private long seen;

	/**
	 * @param subject 그리는 대상(무기). 바뀌면 처음부터 다시 시작한다.
	 * @param motion  지금 동작을 구별하는 값. 평소 자세면 null
	 */
	public float[] update(Object subject, Object motion, float[] target, long now) {
		if (this.subject != subject || this.last == null || this.last.length != target.length
				|| now - this.seen > STALE_MS) {
			this.subject = subject;
			this.motion = motion;
			this.from = null;
		} else if (!Objects.equals(this.motion, motion)) {
			this.motion = motion;
			this.from = this.last.clone();
			this.start = now;
			this.length = motion == null ? OUT_MS : IN_MS;
		}
		this.seen = now;
		float[] out = target.clone();
		if (this.from != null) {
			float w = (now - this.start) / (float) this.length;
			if (w >= 1.0F) {
				this.from = null;
			} else {
				w = Math.max(0.0F, w);
				w = w * w * (3.0F - 2.0F * w);
				for (int i = 0; i < out.length; i++) {
					out[i] = this.from[i] + (out[i] - this.from[i]) * w;
				}
			}
		}
		this.last = out.clone();
		return out;
	}

	/** 아직 이전 자세에서 넘어가는 중인지 */
	public boolean blending() {
		return this.from != null;
	}
}
