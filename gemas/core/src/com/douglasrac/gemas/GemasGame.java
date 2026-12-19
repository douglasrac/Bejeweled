package com.douglasrac.gemas;

import com.badlogic.gdx.Game;
import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.GlyphLayout;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.utils.viewport.ExtendViewport;

public class GemasGame extends Game {
	public static final float WORLD_W = 720f;
	public static final float WORLD_H = 1280f;

	public SpriteBatch batch;
	public ExtendViewport viewport;
	public Assets assets;
	private final GlyphLayout layout = new GlyphLayout();

	@Override
	public void create() {
		batch = new SpriteBatch();
		viewport = new ExtendViewport(WORLD_W, WORLD_H);
		assets = new Assets();
		assets.load();
		Gdx.input.setCatchKey(Input.Keys.BACK, true);
		assets.updateMusic();
		setScreen(new MenuScreen(this));
	}

	@Override
	public void resize(int width, int height) {
		viewport.update(width, height, true);
		super.resize(width, height);
	}

	@Override
	public void dispose() {
		if (getScreen() != null) getScreen().dispose();
		batch.dispose();
		assets.dispose();
	}

	public float worldW() {
		return viewport.getWorldWidth();
	}

	public float worldH() {
		return viewport.getWorldHeight();
	}

	/** Fundo cobrindo a tela inteira, escurecido. */
	public void drawBackground() {
		float w = worldW(), h = worldH();
		float tw = assets.background.getWidth(), th = assets.background.getHeight();
		float scale = Math.max(w / tw, h / th);
		float dw = tw * scale, dh = th * scale;
		batch.setColor(Color.WHITE);
		batch.draw(assets.background, (w - dw) / 2f, (h - dh) / 2f, dw, dh);
		batch.setColor(0.02f, 0.03f, 0.12f, 0.45f);
		batch.draw(assets.white, 0, 0, w, h);
		batch.setColor(Color.WHITE);
	}

	/** Escreve texto centralizado em (cx, cy). */
	public void drawCentered(BitmapFont font, String text, float cx, float cy, Color color) {
		font.setColor(color);
		layout.setText(font, text);
		font.draw(batch, layout, cx - layout.width / 2f, cy + layout.height / 2f);
		font.setColor(Color.WHITE);
	}

	public void drawLeft(BitmapFont font, String text, float x, float cy, Color color) {
		font.setColor(color);
		layout.setText(font, text);
		font.draw(batch, layout, x, cy + layout.height / 2f);
		font.setColor(Color.WHITE);
	}

	public void drawRight(BitmapFont font, String text, float rightX, float cy, Color color) {
		font.setColor(color);
		layout.setText(font, text);
		font.draw(batch, layout, rightX - layout.width, cy + layout.height / 2f);
		font.setColor(Color.WHITE);
	}

	/** Painel arredondado. */
	public void drawPanel(float x, float y, float w, float h, Color color) {
		assets.panel.setColor(color);
		assets.panel.draw(batch, x, y, w, h);
	}
}
