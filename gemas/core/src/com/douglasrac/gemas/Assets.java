package com.douglasrac.gemas;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.Preferences;
import com.badlogic.gdx.audio.Music;
import com.badlogic.gdx.audio.Sound;
import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.Texture.TextureFilter;
import com.badlogic.gdx.graphics.g2d.BitmapFont;
import com.badlogic.gdx.graphics.g2d.NinePatch;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator;
import com.badlogic.gdx.graphics.g2d.freetype.FreeTypeFontGenerator.FreeTypeFontParameter;

/** Carrega e guarda imagens, fontes, sons e preferencias. */
public class Assets {
	public static final String[] GEM_FILES = {
		"gemRed.png", "gemOrange.png", "gemYellow.png", "gemGreen.png",
		"gemBlue.png", "gemPurple.png", "gemWhite.png"
	};

	public final Texture[] gems = new Texture[GEM_FILES.length];
	public Texture background, selector, sparkle, sparkle2, white, glow, round;
	public NinePatch panel;

	public BitmapFont fontSmall, fontMedium, fontLarge, fontTitle, fontDigits, fontDigitsSmall;

	public Sound select, match1, match2, match3, fall;
	public Music music;

	public Preferences prefs;
	public boolean musicOn, soundOn;

	public void load() {
		for (int i = 0; i < GEM_FILES.length; i++) {
			gems[i] = tex(GEM_FILES[i]);
		}
		background = tex("mainMenuBackground.png");
		selector = tex("selector.png");
		sparkle = tex("partc1.png");
		sparkle2 = tex("partc2.png");

		Pixmap px = new Pixmap(4, 4, Pixmap.Format.RGBA8888);
		px.setColor(Color.WHITE);
		px.fill();
		white = new Texture(px);
		px.dispose();

		// Brilho circular suave
		int gs = 128;
		px = new Pixmap(gs, gs, Pixmap.Format.RGBA8888);
		for (int y = 0; y < gs; y++) {
			for (int x = 0; x < gs; x++) {
				float dx = (x + 0.5f - gs / 2f) / (gs / 2f);
				float dy = (y + 0.5f - gs / 2f) / (gs / 2f);
				float d = (float) Math.sqrt(dx * dx + dy * dy);
				float a = Math.max(0f, 1f - d);
				a = a * a;
				px.setColor(1f, 1f, 1f, a);
				px.drawPixel(x, y);
			}
		}
		glow = new Texture(px);
		glow.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		px.dispose();

		// Retangulo arredondado para paineis e botoes
		int rs = 64, r = 22;
		px = new Pixmap(rs, rs, Pixmap.Format.RGBA8888);
		px.setColor(Color.WHITE);
		px.fillRectangle(r, 0, rs - 2 * r, rs);
		px.fillRectangle(0, r, rs, rs - 2 * r);
		px.fillCircle(r, r, r);
		px.fillCircle(rs - r - 1, r, r);
		px.fillCircle(r, rs - r - 1, r);
		px.fillCircle(rs - r - 1, rs - r - 1, r);
		round = new Texture(px);
		round.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		px.dispose();
		panel = new NinePatch(round, r + 2, r + 2, r + 2, r + 2);

		fontSmall = font("normal.ttf", 30, 0);
		fontMedium = font("normal.ttf", 42, 2);
		fontLarge = font("menu.ttf", 64, 3);
		fontTitle = font("menu.ttf", 130, 5);
		fontDigits = font("lcd.ttf", 76, 0);
		fontDigitsSmall = font("lcd.ttf", 44, 0);

		select = Gdx.audio.newSound(Gdx.files.internal("select.ogg"));
		match1 = Gdx.audio.newSound(Gdx.files.internal("match1.ogg"));
		match2 = Gdx.audio.newSound(Gdx.files.internal("match2.ogg"));
		match3 = Gdx.audio.newSound(Gdx.files.internal("match3.ogg"));
		fall = Gdx.audio.newSound(Gdx.files.internal("fall.ogg"));
		music = Gdx.audio.newMusic(Gdx.files.internal("music1.ogg"));
		music.setLooping(true);
		music.setVolume(0.45f);

		prefs = Gdx.app.getPreferences("gemas");
		musicOn = prefs.getBoolean("music", true);
		soundOn = prefs.getBoolean("sound", true);
	}

	private Texture tex(String file) {
		Texture t = new Texture(Gdx.files.internal(file));
		t.setFilter(TextureFilter.Linear, TextureFilter.Linear);
		return t;
	}

	private BitmapFont font(String file, int size, int border) {
		FreeTypeFontGenerator gen = new FreeTypeFontGenerator(Gdx.files.internal(file));
		FreeTypeFontParameter p = new FreeTypeFontParameter();
		p.size = size;
		p.characters = FreeTypeFontGenerator.DEFAULT_CHARS;
		p.minFilter = TextureFilter.Linear;
		p.magFilter = TextureFilter.Linear;
		if (border > 0) {
			p.borderWidth = border;
			p.borderColor = new Color(0f, 0f, 0f, 0.75f);
			p.shadowOffsetY = border;
			p.shadowColor = new Color(0f, 0f, 0f, 0.4f);
		}
		BitmapFont f = gen.generateFont(p);
		gen.dispose();
		return f;
	}

	public void play(Sound s) {
		play(s, 1f);
	}

	public void play(Sound s, float volume) {
		if (soundOn && s != null) {
			s.play(volume);
		}
	}

	public void setMusic(boolean on) {
		musicOn = on;
		prefs.putBoolean("music", on);
		prefs.flush();
		updateMusic();
	}

	public void setSound(boolean on) {
		soundOn = on;
		prefs.putBoolean("sound", on);
		prefs.flush();
	}

	public void updateMusic() {
		if (musicOn) {
			if (!music.isPlaying()) music.play();
		} else {
			music.pause();
		}
	}

	public int getBest(int mode) {
		return prefs.getInteger(mode == GameScreen.MODE_TIMED ? "best_timed" : "best_classic", 0);
	}

	/** Grava o recorde se for maior. Retorna true se foi novo recorde. */
	public boolean submitScore(int mode, int score) {
		if (score > getBest(mode)) {
			prefs.putInteger(mode == GameScreen.MODE_TIMED ? "best_timed" : "best_classic", score);
			prefs.flush();
			return true;
		}
		return false;
	}

	public void dispose() {
		for (Texture t : gems) t.dispose();
		background.dispose();
		selector.dispose();
		sparkle.dispose();
		sparkle2.dispose();
		white.dispose();
		glow.dispose();
		round.dispose();
		fontSmall.dispose();
		fontMedium.dispose();
		fontLarge.dispose();
		fontTitle.dispose();
		fontDigits.dispose();
		fontDigitsSmall.dispose();
		select.dispose();
		match1.dispose();
		match2.dispose();
		match3.dispose();
		fall.dispose();
		music.dispose();
	}
}
