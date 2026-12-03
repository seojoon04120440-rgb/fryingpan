package kr.soundwave.client;

import java.util.List;

import kr.soundwave.party.PartyActionPayload;
import kr.soundwave.party.PartySyncPayload;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;
import net.minecraft.util.Language;

/**
 * 파티 화면: 왼쪽은 내 파티원(체력, ★ 파티장, 파티장은 내보내기), 오른쪽은 초대할 수 있는 접속자,
 * 아래는 나에게 온 초대(수락·거절)와 파티 나가기.
 */
public class PartyScreen extends Screen {
	private static final int W = 330;
	private static final int ROWS = 7;
	private int page;

	/** 낮은 화면(노트북의 큰 GUI 배율 등)에서는 줄 간격을 줄여 모두 화면 안에 들어오게 한다. */
	private boolean compact() {
		return this.height < 276;
	}

	private int rowH() {
		return compact() ? 16 : 20;
	}

	private int panelH() {
		return compact() ? 238 : 270;
	}

	/** 받은 초대 i 번째 줄의 높이 (아래 버튼 줄과 겹치지 않게) */
	private int inviteY(int i) {
		return compact() ? lowerY() + 34 + i * 16 : lowerY() + 36 + i * 18;
	}

	/** 줄 목록 아래 영역(쪽 넘기기, 안내, 초대)이 시작하는 높이 */
	private int lowerY() {
		return 34 + rowH() * ROWS + 2;
	}

	public PartyScreen() {
		super(Text.translatable("screen.soundwave.party"));
	}

	void refresh() {
		this.clearAndInit();
	}

	private int left() {
		return (this.width - W) / 2;
	}

	private int top() {
		return Math.max(2, (this.height - panelH()) / 2);
	}

	private boolean leader() {
		MinecraftClient client = MinecraftClient.getInstance();
		return client.player != null && PartyClient.state.members().stream()
				.anyMatch(m -> m.leader() && m.id().equals(client.player.getUuid()));
	}

	@Override
	protected void init() {
		PartySyncPayload state = PartyClient.state;
		MinecraftClient client = MinecraftClient.getInstance();
		int x0 = left();
		int y0 = top();
		// 내보내기 (파티장만, 나 말고)
		if (leader()) {
			List<PartySyncPayload.Member> members = state.members();
			for (int i = 0; i < members.size() && i < 8; i++) {
				PartySyncPayload.Member m = members.get(i);
				if (client.player != null && m.id().equals(client.player.getUuid())) {
					continue;
				}
				this.addDrawableChild(ButtonWidget.builder(Text.translatable("screen.soundwave.kick"),
						b -> PartyClient.send(PartyActionPayload.KICK, m.id()))
						.dimensions(x0 + 118, y0 + 34 + i * rowH(), 40, 16).build());
			}
		}
		// 초대할 수 있는 사람 (쪽 넘기기)
		List<PartySyncPayload.Entry> candidates = state.candidates();
		int pages = Math.max(1, (candidates.size() + ROWS - 1) / ROWS);
		page = Math.min(page, pages - 1);
		for (int i = 0; i < ROWS; i++) {
			int index = page * ROWS + i;
			if (index >= candidates.size()) {
				break;
			}
			PartySyncPayload.Entry e = candidates.get(index);
			this.addDrawableChild(ButtonWidget.builder(Text.translatable("screen.soundwave.invite"),
					b -> PartyClient.send(PartyActionPayload.INVITE, e.id()))
					.dimensions(x0 + W - 52, y0 + 34 + i * rowH(), 42, 16).build());
		}
		if (pages > 1) {
			this.addDrawableChild(ButtonWidget.builder(Text.literal("◀"), b -> {
				page = (page + pages - 1) % pages;
				refresh();
			}).dimensions(x0 + 172, y0 + lowerY(), 20, 16).build());
			this.addDrawableChild(ButtonWidget.builder(Text.literal("▶"), b -> {
				page = (page + 1) % pages;
				refresh();
			}).dimensions(x0 + W - 30, y0 + lowerY(), 20, 16).build());
		}
		// 나에게 온 초대 (최대 2개)
		List<PartySyncPayload.Entry> invites = state.invites();
		for (int i = 0; i < invites.size() && i < 2; i++) {
			PartySyncPayload.Entry e = invites.get(i);
			int y = y0 + inviteY(i);
			this.addDrawableChild(ButtonWidget.builder(Text.translatable("screen.soundwave.accept"),
					b -> PartyClient.send(PartyActionPayload.ACCEPT, e.id())).dimensions(x0 + W - 110, y, 48, 16).build());
			this.addDrawableChild(ButtonWidget.builder(Text.translatable("screen.soundwave.decline"),
					b -> PartyClient.send(PartyActionPayload.DECLINE, e.id())).dimensions(x0 + W - 58, y, 48, 16).build());
		}
		if (!state.members().isEmpty()) {
			this.addDrawableChild(ButtonWidget.builder(Text.translatable("screen.soundwave.leave"),
					b -> PartyClient.send(PartyActionPayload.LEAVE, PartyActionPayload.NONE))
					.dimensions(x0 + 10, y0 + panelH() - 24, 90, 18).build());
		}
		this.addDrawableChild(ButtonWidget.builder(Text.translatable("gui.done"), b -> this.close())
				.dimensions(x0 + W - 70, y0 + panelH() - 24, 60, 18).build());
	}

	@Override
	public void renderBackground(DrawContext context, int mouseX, int mouseY, float delta) {
		super.renderBackground(context, mouseX, mouseY, delta);
		int x0 = left();
		int y0 = top();
		int h = panelH();
		context.fill(x0, y0, x0 + W, y0 + h, 0xE0101018);
		context.fill(x0, y0, x0 + W, y0 + 1, 0xFFE8F4FF);
		context.fill(x0, y0 + h - 1, x0 + W, y0 + h, 0xFFE8F4FF);
		context.fill(x0 + 164, y0 + 26, x0 + 165, y0 + lowerY() + 18, 0x60FFFFFF);
	}

	@Override
	public void render(DrawContext context, int mouseX, int mouseY, float delta) {
		super.render(context, mouseX, mouseY, delta);
		MinecraftClient client = MinecraftClient.getInstance();
		PartySyncPayload state = PartyClient.state;
		int x0 = left();
		int y0 = top();
		context.drawCenteredTextWithShadow(this.textRenderer, this.title, x0 + W / 2, y0 + 7, 0xFFFFFFFF);
		// 왼쪽: 파티원
		context.drawTextWithShadow(this.textRenderer, Text.translatable("screen.soundwave.members",
				state.members().size(), kr.soundwave.party.Party.MAX), x0 + 10, y0 + 22, 0xFFB8D8FF);
		if (state.members().isEmpty()) {
			context.drawTextWithShadow(this.textRenderer, Text.translatable("screen.soundwave.no_party"), x0 + 10,
					y0 + 38, 0xFF909098);
			context.drawTextWithShadow(this.textRenderer, Text.translatable("screen.soundwave.no_party2"), x0 + 10,
					y0 + 50, 0xFF909098);
		}
		for (int i = 0; i < state.members().size() && i < 8; i++) {
			PartyClient.drawMember(context, client, state.members().get(i), x0 + 10, y0 + 36 + i * rowH(), 100);
		}
		// 오른쪽: 초대할 사람
		context.drawTextWithShadow(this.textRenderer, Text.translatable("screen.soundwave.online"), x0 + 172, y0 + 22,
				0xFFB8D8FF);
		List<PartySyncPayload.Entry> candidates = state.candidates();
		if (candidates.isEmpty()) {
			context.drawTextWithShadow(this.textRenderer, Text.translatable("screen.soundwave.nobody"), x0 + 172, y0 + 38,
					0xFF909098);
		}
		for (int i = 0; i < ROWS; i++) {
			int index = page * ROWS + i;
			if (index >= candidates.size()) {
				break;
			}
			String name = candidates.get(index).name();
			if (this.textRenderer.getWidth(name) > 100) {
				name = this.textRenderer.trimToWidth(name, 96) + "…";
			}
			context.drawTextWithShadow(this.textRenderer, name, x0 + 172, y0 + 38 + i * rowH(), 0xFFFFFFFF);
		}
		// 아래: 초대
		List<PartySyncPayload.Entry> invites = state.invites();
		for (int i = 0; i < invites.size() && i < 2; i++) {
			context.drawTextWithShadow(this.textRenderer, Text.translatable("screen.soundwave.invite_from",
					invites.get(i).name()), x0 + 10, y0 + inviteY(i) + 4, 0xFFFFD36A);
		}
		// 안내 한 줄: 다른 언어에서 길어지면 판 안에서 자른다.
		context.drawTextWithShadow(this.textRenderer, Language.getInstance().reorder(this.textRenderer.trimToWidth(
				Text.translatable("screen.soundwave.hint"), W - 20)), x0 + 10, y0 + lowerY() + 21, 0xFF7F8A99);
	}

	@Override
	public boolean shouldPause() {
		return false;
	}
}
