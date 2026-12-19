package com.douglasrac.gemas;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Input;
import com.badlogic.gdx.InputAdapter;
import com.badlogic.gdx.ScreenAdapter;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.math.Vector2;
import com.badlogic.gdx.utils.Align;
import com.badlogic.gdx.utils.Array;
import com.badlogic.gdx.utils.ScreenUtils;

/** Menu principal e tela "Como jogar". */
public class MenuScreen extends ScreenAdapter {
	private final GemasGame game;
	private final Assets assets;

	private final Button classicButton = new Button("Clássico", new Color(0.2f, 0.6f, 0.3f, 1f));
	private final Button timedButton = new Button("Contra o tempo", new Color(0.85f, 0.45f, 0.1f, 1f));
	private final Button howButton = new Button("Como jogar", new Color(0.15f, 0.55f, 0.85f, 1f));
	private final Button musicButton = new Button("", new Color(0.4f, 0.3f, 0.7f, 1f));
	private final Button soundButton = new Button("", new Color(0.4f, 0.3f, 0.7f, 1f));
	private final Button backButton = new Button("Voltar", new Color(0.7f, 0.2f, 0.25f, 1f));
	private final Array<Button> menuButtons = new Array<Button>();
	private Button pressedButton;
	private boolean howto;

	private static class Deco {
		float x, y, speed, rot, vrot, size;
		int color;
	}

	private final Array<Deco> decos = new Array<Deco>();
	private float time;
	private final Vector2 touch = new Vector2();
	private final Color tmp = new Color();

	private static final String HOWTO =
			"Troque duas gemas vizinhas para formar uma linha de 3 ou mais da mesma cor.\n\n"
			+ "Para trocar, arraste a gema na direção da vizinha, ou toque numa e depois na outra.\n\n"
			+ "4 em linha (ou em L/T) cria uma Gema de Fogo, que explode as 8 vizinhas.\n\n"
			+ "5 em linha cria um Hipercubo: troque-o com qualquer gema para eliminar todas daquela cor.\n\n"
			+ "Clássico: sem tempo, termina quando não houver mais jogadas.\n"
			+ "Contra o tempo: faça o máximo de pontos em 90 segundos.";

	public MenuScreen(GemasGame game) {
		this.game = game;
		this.assets = game.assets;
		menuButtons.addAll(classicButton, timedButton, howButton, musicButton, soundButton);
		for (int i = 0; i < 16; i++) {
			Deco d = new Deco();
			resetDeco(d, true);
			decos.add(d);
		}
	}

	private void resetDeco(Deco d, boolean anywhere) {
		float w = GemasGame.WORLD_W * 1.2f, h = GemasGame.WORLD_H * 1.3f;
		d.x = MathUtils.random(-40f, w);
		d.y = anywhere ? MathUtils.random(0f, h) : h + MathUtils.random(50f, 300f);
		d.speed = MathUtils.random(40f, 110f);
		d.rot = MathUtils.random(360f);
		d.vrot = MathUtils.random(-40f, 40f);
		d.size = MathUtils.random(50f, 100f);
		d.color = MathUtils.random(Board.COLORS - 1);
	}

	@Override
	public void show() {
		Gdx.input.setInputProcessor(new TouchInput());
	}

	@Override
	public void resize(int width, int height) {
		float w = game.worldW(), h = game.worldH();
		float bw = Math.min(w - 120, 560), bh = 116, x = (w - bw) / 2f;
		float y = h * 0.56f;
		classicButton.set(x, y, bw, bh);
		timedButton.set(x, y - 175, bw, bh);
		howButton.set(x, y - 350, bw, bh);
		float sw = (bw - 20) / 2f;
		musicButton.set(x, y - 500, sw, 100);
		soundButton.set(x + sw + 20, y - 500, sw, 100);
		backButton.set(x, 60, bw, bh);
	}

	@Override
	public void render(float delta) {
		delta = Math.min(delta, 1f / 20f);
		time += delta;
		for (Deco d : decos) {
			d.y -= d.speed * delta;
			d.rot += d.vrot * delta;
			if (d.y < -120) resetDeco(d, false);
		}

		ScreenUtils.clear(0, 0, 0, 1);
		game.viewport.apply();
		SpriteBatch batch = game.batch;
		batch.setProjectionMatrix(game.viewport.getCamera().combined);
		batch.begin();
		game.drawBackground();

		for (Deco d : decos) {
			Texture t = assets.gems[d.color];
			batch.setColor(1f, 1f, 1f, 0.35f);
			batch.draw(t, d.x - d.size / 2, d.y - d.size / 2, d.size / 2, d.size / 2, d.size, d.size, 1f, 1f, d.rot,
					0, 0, t.getWidth(), t.getHeight(), false, false);
		}
		batch.setColor(Color.WHITE);

		float w = game.worldW(), h = game.worldH();
		if (howto) {
			drawHowto(w, h);
		} else {
			float bob = MathUtils.sin(time * 2f) * 8f;
			game.drawCentered(assets.fontTitle, "Gemas", w / 2f, h * 0.82f + bob, tmp.set(1f, 0.92f, 0.55f, 1f));
			game.drawCentered(assets.fontSmall, "Combine 3 ou mais gemas iguais", w / 2f, h * 0.82f - 110, tmp.set(0.85f, 0.9f, 1f, 1f));

			musicButton.text = assets.musicOn ? "Música: sim" : "Música: não";
			soundButton.text = assets.soundOn ? "Som: sim" : "Som: não";
			musicButton.color.set(assets.musicOn ? 0.4f : 0.35f, assets.musicOn ? 0.3f : 0.35f, assets.musicOn ? 0.7f : 0.4f, 1f);
			soundButton.color.set(assets.soundOn ? 0.4f : 0.35f, assets.soundOn ? 0.3f : 0.35f, assets.soundOn ? 0.7f : 0.4f, 1f);
			for (Button b : menuButtons) b.draw(game, b == musicButton || b == soundButton ? assets.fontSmall : assets.fontMedium);

			tmp.set(1f, 0.85f, 0.3f, 1f);
			game.drawCentered(assets.fontSmall, "Recorde: " + assets.getBest(GameScreen.MODE_CLASSIC),
					w / 2f, classicButton.rect.y - 26, tmp);
			game.drawCentered(assets.fontSmall, "Recorde: " + assets.getBest(GameScreen.MODE_TIMED),
					w / 2f, timedButton.rect.y - 26, tmp);
		}
		batch.end();
	}

	private void drawHowto(float w, float h) {
		float px = 30, py = 210, pw = w - 60, ph = h - 320;
		game.drawPanel(px, py, pw, ph, tmp.set(0.06f, 0.1f, 0.28f, 0.92f));
		game.drawCentered(assets.fontLarge, "Como jogar", w / 2f, py + ph - 80, Color.WHITE);
		assets.fontSmall.setColor(Color.WHITE);
		assets.fontSmall.draw(game.batch, HOWTO, px + 40, py + ph - 160, pw - 80, Align.left, true);
		backButton.draw(game, assets.fontMedium);
	}

	private Array<Button> active() {
		Array<Button> a = new Array<Button>();
		if (howto) a.add(backButton);
		else a.addAll(menuButtons);
		return a;
	}

	private void action(Button b) {
		assets.play(assets.select, 0.7f);
		if (b == classicButton) {
			game.setScreen(new GameScreen(game, GameScreen.MODE_CLASSIC));
			dispose();
		} else if (b == timedButton) {
			game.setScreen(new GameScreen(game, GameScreen.MODE_TIMED));
			dispose();
		} else if (b == howButton) {
			howto = true;
		} else if (b == backButton) {
			howto = false;
		} else if (b == musicButton) {
			assets.setMusic(!assets.musicOn);
		} else if (b == soundButton) {
			assets.setSound(!assets.soundOn);
		}
	}

	private class TouchInput extends InputAdapter {
		@Override
		public boolean touchDown(int screenX, int screenY, int pointer, int button) {
			if (pointer != 0) return false;
			game.viewport.unproject(touch.set(screenX, screenY));
			for (Button b : active()) {
				if (b.contains(touch.x, touch.y)) {
					pressedButton = b;
					b.pressed = true;
					return true;
				}
			}
			return true;
		}

		@Override
		public boolean touchDragged(int screenX, int screenY, int pointer) {
			if (pointer != 0 || pressedButton == null) return false;
			game.viewport.unproject(touch.set(screenX, screenY));
			pressedButton.pressed = pressedButton.contains(touch.x, touch.y);
			return true;
		}

		@Override
		public boolean touchUp(int screenX, int screenY, int pointer, int button) {
			if (pointer != 0 || pressedButton == null) return false;
			game.viewport.unproject(touch.set(screenX, screenY));
			Button b = pressedButton;
			b.pressed = false;
			pressedButton = null;
			if (b.contains(touch.x, touch.y)) action(b);
			return true;
		}

		@Override
		public boolean keyDown(int keycode) {
			if (keycode == Input.Keys.BACK || keycode == Input.Keys.ESCAPE) {
				if (howto) howto = false;
				else Gdx.app.exit();
				return true;
			}
			return false;
		}
	}
}
