package com.douglasrac.gemas;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.math.Rectangle;

/** Botao simples: retangulo arredondado com texto. */
public class Button {
	public final Rectangle rect = new Rectangle();
	public String text;
	public final Color color;
	public boolean pressed;
	public boolean visible = true;

	private static final Color TMP = new Color();

	public Button(String text, Color color) {
		this.text = text;
		this.color = new Color(color);
	}

	public void set(float x, float y, float w, float h) {
		rect.set(x, y, w, h);
	}

	public boolean contains(float x, float y) {
		return visible && rect.contains(x, y);
	}

	public void draw(GemasGame game, BitmapFont font) {
		if (!visible) return;
		float inset = pressed ? 4f : 0f;
		// sombra
		game.drawPanel(rect.x + 2, rect.y - 6, rect.width - 4, rect.height, TMP.set(0f, 0f, 0f, 0.35f));
		TMP.set(color);
		if (pressed) TMP.mul(0.8f, 0.8f, 0.8f, 1f);
		game.drawPanel(rect.x + inset, rect.y + inset - (pressed ? 4f : 0f), rect.width - 2 * inset, rect.height - 2 * inset, TMP);
		// faixa de brilho no topo
		TMP.set(1f, 1f, 1f, 0.14f);
		game.drawPanel(rect.x + 8 + inset, rect.y + rect.height * 0.5f, rect.width - 16 - 2 * inset, rect.height * 0.42f - inset, TMP);
		game.drawCentered(font, text, rect.x + rect.width / 2f, rect.y + rect.height / 2f - (pressed ? 4f : 0f), Color.WHITE);
	}
}
