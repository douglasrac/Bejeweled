package com.douglasrac.gemas;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ScreenUtils;

public class GameScreen extends ScreenAdapter implements Board.Listener {
	public static final int MODE_CLASSIC = 0;
	public static final int MODE_TIMED = 1;
	private static final float TIME_LIMIT = 90f;

	private enum Overlay { NONE, PAUSE, GAMEOVER }

	private final GemasGame game;
	private final Assets assets;
	private final int mode;
	private final Board board;

	private int score;
	private float shownScore;
	private int best;
	private int level, levelStart, levelGoal;
	private float timeLeft;
	private float idleTimer;
	private Overlay overlay = Overlay.NONE;
	private String gameOverTitle = "";
	private boolean newRecord;

	// selecao / arrasto
	private int selC = -1, selR = -1;
	private boolean dragging, tappedSelected;
	private float downX, downY;

	// botoes
	private final Button hintButton = new Button("Dica", new Color(0.15f, 0.55f, 0.85f, 1f));
	private final Button musicButton = new Button("Música", new Color(0.2f, 0.6f, 0.3f, 1f));
	private final Button pauseButton = new Button("Pausa", new Color(0.55f, 0.3f, 0.75f, 1f));

	private final Button resumeButton = new Button("Continuar", new Color(0.2f, 0.6f, 0.3f, 1f));
	private final Button restartButton = new Button("Reiniciar", new Color(0.85f, 0.5f, 0.1f, 1f));
	private final Button musicToggle = new Button("", new Color(0.15f, 0.55f, 0.85f, 1f));
	private final Button soundToggle = new Button("", new Color(0.15f, 0.55f, 0.85f, 1f));
	private final Button menuButton = new Button("Menu principal", new Color(0.7f, 0.2f, 0.25f, 1f));

	private final Button againButton = new Button("Jogar de novo", new Color(0.2f, 0.6f, 0.3f, 1f));
	private final Button overMenuButton = new Button("Menu principal", new Color(0.7f, 0.2f, 0.25f, 1f));

	private final Array<Button> hudButtons = new Array<Button>();
	private final Array<Button> pauseButtons = new Array<Button>();
	private final Array<Button> overButtons = new Array<Button>();
	private Button pressedButton;

	private float panelX, panelY, panelW, panelH; // painel dos overlays
	private float hudY, hudH;

	private final Vector2 touch = new Vector2();
	private final Color tmp = new Color();

	public GameScreen(GemasGame game, int mode) {
		this.game = game;
		this.assets = game.assets;
		this.mode = mode;
		this.board = new Board(game, this);
		hudButtons.addAll(hintButton, musicButton, pauseButton);
		pauseButtons.addAll(resumeButton, restartButton, musicToggle, soundToggle, menuButton);
		overButtons.addAll(againButton, overMenuButton);
		restart();
	}

	private void restart() {
		score = 0;
		shownScore = 0;
		best = assets.getBest(mode);
		level = 1;
		levelStart = 0;
		levelGoal = 1500;
		timeLeft = TIME_LIMIT;
		idleTimer = 0;
		selC = selR = -1;
		dragging = false;
		overlay = Overlay.NONE;
		newRecord = false;
		board.newBoard();
	}

	@Override
	public void show() {
		Gdx.input.setInputProcessor(new TouchInput());
	}

	@Override
	public void resize(int width, int height) {
		layout();
	}

	private void layout() {
		float w = game.worldW(), h = game.worldH();
		float bottomBarY = 36, bottomBarH = 112;
		hudH = 230;
		hudY = h - 28 - hudH;

		float cell = Math.min((w - 48) / Board.N, 86f);
		float size = cell * Board.N;
		float top = hudY - 30;
		float bottom = bottomBarY + bottomBarH + 34;
		float bx = (w - size) / 2f;
		float by = bottom + Math.max(0, (top - bottom - size) / 2f);
		board.setLayout(bx, by, cell);

		float gap = 16, bw = (w - 48 - 2 * gap) / 3f;
		hintButton.set(24, bottomBarY, bw, bottomBarH);
		musicButton.set(24 + bw + gap, bottomBarY, bw, bottomBarH);
		pauseButton.set(24 + 2 * (bw + gap), bottomBarY, bw, bottomBarH);

		panelW = Math.min(w - 60, 600);
		panelH = 900;
		panelX = (w - panelW) / 2f;
		panelY = (h - panelH) / 2f;
		float btnW = panelW - 80, btnH = 110, bx2 = panelX + 40;
		float y = panelY + panelH - 210;
		for (Button b : pauseButtons) {
			b.set(bx2, y - btnH, btnW, btnH);
			y -= btnH + 22;
		}
		againButton.set(bx2, panelY + 190, btnW, btnH);
		overMenuButton.set(bx2, panelY + 50, btnW, btnH);
	}

	// ----------------------------------------------------------------- eventos do tabuleiro

	@Override
	public void onScore(int points) {
		score += points;
		if (mode == MODE_CLASSIC) {
			while (score >= levelGoal) {
				level++;
				levelStart = levelGoal;
				levelGoal = levelStart + 1500 + (level - 1) * 500;
				board.addPopup("Nível " + level + "!", game.worldW() / 2f,
						board.originY + board.cell * Board.N / 2f + board.cell, Color.GOLD);
			}
		}
	}

	@Override
	public void onBoardSettled() {
		if (overlay != Overlay.NONE) return;
		if (mode == MODE_TIMED && timeLeft <= 0) {
			gameOver("Tempo esgotado!");
			return;
		}
		if (!board.findMove()) {
			if (mode == MODE_CLASSIC) {
				gameOver("Sem mais jogadas");
			} else {
				board.shuffle();
			}
		}
	}

	@Override
	public void onMove() {
		idleTimer = 0;
	}

	private void gameOver(String title) {
		gameOverTitle = title;
		newRecord = assets.submitScore(mode, score);
		best = assets.getBest(mode);
		overlay = Overlay.GAMEOVER;
		selC = selR = -1;
	}

	// ----------------------------------------------------------------- ciclo

	@Override
	public void render(float delta) {
		delta = Math.min(delta, 1f / 20f);
		update(delta);

		ScreenUtils.clear(0, 0, 0, 1);
		game.viewport.apply();
		SpriteBatch batch = game.batch;
		batch.setProjectionMatrix(game.viewport.getCamera().combined);
		batch.begin();
		game.drawBackground();
		drawHud();
		board.render(batch, selC, selR);
		musicButton.text = assets.musicOn ? "Música" : "Sem música";
		musicButton.color.set(assets.musicOn ? 0.2f : 0.4f, assets.musicOn ? 0.6f : 0.4f, assets.musicOn ? 0.3f : 0.45f, 1f);
		for (Button b : hudButtons) b.draw(game, assets.fontMedium);

		if (overlay == Overlay.PAUSE) drawPause();
		else if (overlay == Overlay.GAMEOVER) drawGameOver();
		batch.end();
	}

	private void update(float dt) {
		if (overlay != Overlay.NONE) return;
		board.update(dt);
		shownScore += (score - shownScore) * Math.min(1f, dt * 8f);
		if (Math.abs(score - shownScore) < 1f) shownScore = score;

		if (mode == MODE_TIMED && timeLeft > 0) {
			timeLeft -= dt;
			if (timeLeft <= 0) {
				timeLeft = 0;
				selC = selR = -1;
				if (board.isIdle()) gameOver("Tempo esgotado!");
			}
		}

		if (board.isIdle()) {
			idleTimer += dt;
			if (idleTimer > 15f && board.hintTime <= 0) {
				board.showHint();
				idleTimer = 8f;
			}
		}
	}

	private void drawHud() {
		float w = game.worldW();
		game.drawPanel(24, hudY, w - 48, hudH, tmp.set(0.03f, 0.05f, 0.15f, 0.8f));

		float top = hudY + hudH;
		game.drawLeft(assets.fontSmall, "PONTOS", 52, top - 38, tmp.set(0.7f, 0.8f, 1f, 1f));
		game.drawLeft(assets.fontDigits, String.valueOf((int) shownScore), 50, top - 104, Color.WHITE);
		game.drawRight(assets.fontSmall, "RECORDE", w - 52, top - 38, tmp.set(0.7f, 0.8f, 1f, 1f));
		game.drawRight(assets.fontDigitsSmall, String.valueOf(Math.max(best, score)), w - 52, top - 88, Color.GOLD);

		float barX = 52, barW = w - 104, barH = 34, barY = hudY + 30;
		float progress;
		String label;
		Color fill;
		if (mode == MODE_CLASSIC) {
			progress = (score - levelStart) / (float) (levelGoal - levelStart);
			label = "Nível " + level;
			fill = tmp.set(0.3f, 0.75f, 1f, 1f);
		} else {
			progress = timeLeft / TIME_LIMIT;
			int secs = (int) Math.ceil(timeLeft);
			label = "Tempo " + (secs / 60) + ":" + (secs % 60 < 10 ? "0" : "") + (secs % 60);
			if (timeLeft < 10) fill = tmp.set(1f, 0.3f + 0.2f * MathUtils.sin(board.time * 12f), 0.25f, 1f);
			else fill = tmp.set(0.4f, 0.9f, 0.4f, 1f);
		}
		progress = MathUtils.clamp(progress, 0f, 1f);
		game.drawLeft(assets.fontSmall, label, barX, barY + barH + 26, Color.WHITE);
		game.drawPanel(barX, barY, barW, barH, new Color(1f, 1f, 1f, 0.12f));
		if (progress > 0.02f) {
			float fw = Math.max(barH, barW * progress);
			game.drawPanel(barX, barY, fw, barH, fill);
		}
	}

	private void drawDim() {
		game.batch.setColor(0f, 0f, 0.03f, 0.72f);
		game.batch.draw(assets.white, 0, 0, game.worldW(), game.worldH());
		game.batch.setColor(Color.WHITE);
	}

	private void drawPause() {
		drawDim();
		game.drawPanel(panelX, panelY, panelW, panelH, tmp.set(0.08f, 0.12f, 0.3f, 0.96f));
		game.drawCentered(assets.fontLarge, "Pausa", panelX + panelW / 2f, panelY + panelH - 100, Color.WHITE);
		musicToggle.text = assets.musicOn ? "Música: ligada" : "Música: desligada";
		soundToggle.text = assets.soundOn ? "Som: ligado" : "Som: desligado";
		musicToggle.color.set(assets.musicOn ? 0.15f : 0.4f, assets.musicOn ? 0.55f : 0.4f, assets.musicOn ? 0.85f : 0.45f, 1f);
		soundToggle.color.set(assets.soundOn ? 0.15f : 0.4f, assets.soundOn ? 0.55f : 0.4f, assets.soundOn ? 0.85f : 0.45f, 1f);
		for (Button b : pauseButtons) b.draw(game, assets.fontMedium);
	}

	private void drawGameOver() {
		drawDim();
		game.drawPanel(panelX, panelY, panelW, panelH, tmp.set(0.08f, 0.12f, 0.3f, 0.96f));
		float cx = panelX + panelW / 2f, top = panelY + panelH;
		game.drawCentered(assets.fontLarge, "Fim de jogo", cx, top - 100, Color.WHITE);
		game.drawCentered(assets.fontMedium, gameOverTitle, cx, top - 190, tmp.set(0.75f, 0.85f, 1f, 1f));
		game.drawCentered(assets.fontSmall, "PONTOS", cx, top - 290, tmp.set(0.7f, 0.8f, 1f, 1f));
		game.drawCentered(assets.fontDigits, String.valueOf(score), cx, top - 370, Color.WHITE);
		if (newRecord) {
			float p = 0.75f + 0.25f * MathUtils.sin(board.time * 6f);
			game.drawCentered(assets.fontLarge, "Novo recorde!", cx, top - 480, tmp.set(1f, 0.84f * p + 0.1f, 0.1f, 1f));
		} else {
			game.drawCentered(assets.fontMedium, "Recorde: " + best, cx, top - 480, Color.GOLD);
		}
		if (mode == MODE_CLASSIC) {
			game.drawCentered(assets.fontSmall, "Nível alcançado: " + level, cx, top - 560, Color.WHITE);
		}
		for (Button b : overButtons) b.draw(game, assets.fontMedium);
		board.time += Gdx.graphics.getDeltaTime();
	}

	// ----------------------------------------------------------------- acoes

	private void action(Button b) {
		assets.play(assets.select, 0.7f);
		if (b == hintButton) {
			board.showHint();
			idleTimer = 0;
		} else if (b == musicButton || b == musicToggle) {
			assets.setMusic(!assets.musicOn);
		} else if (b == soundToggle) {
			assets.setSound(!assets.soundOn);
		} else if (b == pauseButton) {
			overlay = Overlay.PAUSE;
		} else if (b == resumeButton) {
			overlay = Overlay.NONE;
		} else if (b == restartButton || b == againButton) {
			restart();
		} else if (b == menuButton || b == overMenuButton) {
			if (overlay == Overlay.PAUSE && score > 0) assets.submitScore(mode, score);
			game.setScreen(new MenuScreen(game));
			dispose();
		}
	}

	private Array<Button> activeButtons() {
		if (overlay == Overlay.PAUSE) return pauseButtons;
		if (overlay == Overlay.GAMEOVER) return overButtons;
		return hudButtons;
	}

	@Override
	public void pause() {
		if (overlay == Overlay.NONE) overlay = Overlay.PAUSE;
		if (score > 0) assets.submitScore(mode, score);
	}

	private class TouchInput extends InputAdapter {
		@Override
		public boolean touchDown(int screenX, int screenY, int pointer, int button) {
			if (pointer != 0) return false;
			game.viewport.unproject(touch.set(screenX, screenY));
			float x = touch.x, y = touch.y;

			for (Button b : activeButtons()) {
				if (b.contains(x, y)) {
					pressedButton = b;
					b.pressed = true;
					return true;
				}
			}
			if (overlay != Overlay.NONE) return true;
			if (!board.isIdle() || (mode == MODE_TIMED && timeLeft <= 0)) return true;

			int c = board.cellCol(x), r = board.cellRow(y);
			if (!board.inside(c, r)) {
				selC = selR = -1;
				return true;
			}
			if (selC >= 0 && Math.abs(selC - c) + Math.abs(selR - r) == 1) {
				board.trySwap(selC, selR, c, r);
				selC = selR = -1;
				dragging = false;
				return true;
			}
			tappedSelected = (c == selC && r == selR);
			if (!tappedSelected) {
				selC = c;
				selR = r;
				assets.play(assets.select, 0.5f);
			}
			dragging = true;
			downX = x;
			downY = y;
			return true;
		}

		@Override
		public boolean touchDragged(int screenX, int screenY, int pointer) {
			if (pointer != 0) return false;
			game.viewport.unproject(touch.set(screenX, screenY));
			if (pressedButton != null) {
				pressedButton.pressed = pressedButton.contains(touch.x, touch.y);
				return true;
			}
			if (!dragging || selC < 0 || overlay != Overlay.NONE) return true;
			float dx = touch.x - downX, dy = touch.y - downY;
			float limit = board.cell * 0.4f;
			if (Math.abs(dx) < limit && Math.abs(dy) < limit) return true;
			int tc = selC, tr = selR;
			if (Math.abs(dx) > Math.abs(dy)) tc += dx > 0 ? 1 : -1;
			else tr += dy > 0 ? 1 : -1;
			if (board.inside(tc, tr)) board.trySwap(selC, selR, tc, tr);
			selC = selR = -1;
			dragging = false;
			tappedSelected = false;
			return true;
		}

		@Override
		public boolean touchUp(int screenX, int screenY, int pointer, int button) {
			if (pointer != 0) return false;
			game.viewport.unproject(touch.set(screenX, screenY));
			if (pressedButton != null) {
				Button b = pressedButton;
				b.pressed = false;
				pressedButton = null;
				if (b.contains(touch.x, touch.y)) action(b);
				return true;
			}
			if (dragging && tappedSelected) selC = selR = -1;
			dragging = false;
			tappedSelected = false;
			return true;
		}

		@Override
		public boolean keyDown(int keycode) {
			if (keycode == com.badlogic.gdx.Input.Keys.BACK || keycode == com.badlogic.gdx.Input.Keys.ESCAPE) {
				if (overlay == Overlay.NONE) overlay = Overlay.PAUSE;
				else if (overlay == Overlay.PAUSE) overlay = Overlay.NONE;
				else {
					game.setScreen(new MenuScreen(game));
					dispose();
				}
				return true;
			}
			return false;
		}
	}
}
