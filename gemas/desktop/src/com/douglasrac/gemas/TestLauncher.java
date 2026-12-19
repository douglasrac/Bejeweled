package com.douglasrac.gemas;

import com.badlogic.gdx.Gdx;
import com.badlogic.gdx.InputProcessor;
import com.badlogic.gdx.graphics.Pixmap;
import com.badlogic.gdx.graphics.PixmapIO;
import com.badlogic.gdx.utils.ScreenUtils;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3Application;
import com.badlogic.gdx.backends.lwjgl3.Lwjgl3ApplicationConfiguration;

/** Roda o jogo, simula toques e salva prints (teste automatico). */
public class TestLauncher {
	static String outDir;

	public static void main(String[] args) {
		outDir = args.length > 0 ? args[0] : "shots";
		new java.io.File(outDir).mkdirs();
		Lwjgl3ApplicationConfiguration cfg = new Lwjgl3ApplicationConfiguration();
		cfg.setWindowedMode(450, 975); // proporcao de celular moderno (20:9 aprox.)
		cfg.disableAudio(true);
		cfg.setForegroundFPS(60);
		cfg.useVsync(false);
		new Lwjgl3Application(new ScriptedGame(), cfg);
	}

	static class ScriptedGame extends GemasGame {
		int frame;
		final StringBuilder log = new StringBuilder();

		void shot(String name) {
			Pixmap p = Pixmap.createFromFrameBuffer(0, 0, Gdx.graphics.getBackBufferWidth(), Gdx.graphics.getBackBufferHeight());
			// inverte verticalmente
			Pixmap f = new Pixmap(p.getWidth(), p.getHeight(), p.getFormat());
			for (int y = 0; y < p.getHeight(); y++)
				f.drawPixmap(p, 0, y, 0, p.getHeight() - 1 - y, p.getWidth(), 1);
			PixmapIO.writePNG(Gdx.files.absolute(outDir + "/" + name + ".png"), f, 0, false);
			p.dispose();
			f.dispose();
		}

		int[] screenOf(float wx, float wy) {
			// inverso do unproject: mundo -> tela (y para baixo)
			com.badlogic.gdx.math.Vector3 v = new com.badlogic.gdx.math.Vector3(wx, wy, 0);
			viewport.getCamera().project(v, viewport.getScreenX(), viewport.getScreenY(),
					viewport.getScreenWidth(), viewport.getScreenHeight());
			return new int[] { Math.round(v.x), Math.round(Gdx.graphics.getHeight() - v.y) };
		}

		void tap(float wx, float wy) {
			InputProcessor ip = Gdx.input.getInputProcessor();
			int[] s = screenOf(wx, wy);
			ip.touchDown(s[0], s[1], 0, 0);
			ip.touchUp(s[0], s[1], 0, 0);
		}

		void swipe(float x1, float y1, float x2, float y2) {
			InputProcessor ip = Gdx.input.getInputProcessor();
			int[] a = screenOf(x1, y1), b = screenOf(x2, y2);
			ip.touchDown(a[0], a[1], 0, 0);
			ip.touchDragged((a[0] + b[0]) / 2, (a[1] + b[1]) / 2, 0);
			ip.touchDragged(b[0], b[1], 0);
			ip.touchUp(b[0], b[1], 0, 0);
		}

		GameScreen gs() {
			return getScreen() instanceof GameScreen ? (GameScreen) getScreen() : null;
		}

		void log(String s) {
			log.append(frame).append(": ").append(s).append('\n');
			System.out.println("[teste] " + s);
		}

		@Override
		public void render() {
			super.render();
			frame++;
			try {
				script();
			} catch (Throwable t) {
				log("ERRO " + t);
				t.printStackTrace();
				finish();
			}
		}

		void cellCenter(Board b, int c, int r, float[] out) {
			out[0] = b.originX + (c + 0.5f) * b.cell;
			out[1] = b.originY + (r + 0.5f) * b.cell;
		}

		int scoreBefore;

		void script() {
			float[] p1 = new float[2], p2 = new float[2];
			if (frame == 40) {
				shot("1_menu");
				log("menu ok, tocando em Classico");
				// botao Classico: y = h*0.56 .. +116
				tap(worldW() / 2f, worldH() * 0.56f + 58);
			}
			if (frame == 200) {
				GameScreen g = gs();
				log("tela de jogo: " + (g != null) + " fase=" + (g != null ? g.board.phase : null));
				shot("2_jogo");
			}
			if (frame == 205) {
				GameScreen g = gs();
				Board b = g.board;
				b.findMove();
				log("jogada encontrada: " + b.hintX1 + "," + b.hintY1 + " -> " + b.hintX2 + "," + b.hintY2);
				cellCenter(b, b.hintX1, b.hintY1, p1);
				cellCenter(b, b.hintX2, b.hintY2, p2);
				swipe(p1[0], p1[1], p2[0], p2[1]);
				log("apos arrastar: fase=" + b.phase);
			}
			if (frame == 222) shot("3_combinando");
			if (frame == 330) {
				GameScreen g = gs();
				log("fase apos cascata=" + g.board.phase);
				shot("4_apos_jogada");
				// toque-toque
				Board b = g.board;
				if (b.isIdle() && b.findMove()) {
					cellCenter(b, b.hintX1, b.hintY1, p1);
					cellCenter(b, b.hintX2, b.hintY2, p2);
					tap(p1[0], p1[1]);
					tap(p2[0], p2[1]);
					log("toque-toque: fase=" + b.phase);
				}
			}
			if (frame == 450) {
				GameScreen g = gs();
				// botao Dica
				tap(24 + 40, 36 + 56);
				log("dica: tempo=" + g.board.hintTime);
			}
			if (frame == 470) shot("5_dica");
			if (frame == 480) {
				// botao Musica (meio)
				boolean before = assets.musicOn;
				tap(worldW() / 2f, 36 + 56);
				log("musica antes=" + before + " depois=" + assets.musicOn);
			}
			if (frame == 490) {
				// botao Pausa (direita)
				tap(worldW() - 24 - 40, 36 + 56);
				log("pausa: overlay=" + gs().overlay);
			}
			if (frame == 500) shot("6_pausa");
			if (frame == 505) {
				// Som (4o botao do painel)
				boolean before = assets.soundOn;
				float panelH = 900, panelY = (worldH() - panelH) / 2f;
				float y = panelY + panelH - 210 - 3 * (110 + 22) - 55;
				tap(worldW() / 2f, y);
				log("som antes=" + before + " depois=" + assets.soundOn);
				// Continuar
				tap(worldW() / 2f, panelY + panelH - 210 - 55);
				log("continuar: overlay=" + gs().overlay);
			}
			if (frame == 520) {
				// forca fim de jogo para ver a tela
				log("forcando fim de jogo");
				gs().onScore(1234);
			}
			if (frame == 560) {
				GameScreen g = gs();
				java.lang.reflect.Method m;
				try {
					m = GameScreen.class.getDeclaredMethod("gameOver", String.class);
					m.setAccessible(true);
					m.invoke(g, "Sem mais jogadas");
				} catch (Exception e) {
					log("erro reflect " + e);
				}
			}
			if (frame == 580) shot("7_fim");
			if (frame == 590) {
				float panelH = 900, panelY = (worldH() - panelH) / 2f;
				tap(worldW() / 2f, panelY + 50 + 55); // menu principal
				log("voltou ao menu: " + (getScreen() instanceof MenuScreen));
				// liga de volta musica/som nas preferencias de teste
				assets.setMusic(true);
				assets.setSound(true);
			}
			if (frame == 600) {
				tap(worldW() / 2f, worldH() * 0.56f - 175 + 58); // contra o tempo
			}
			if (frame == 760) {
				log("modo tempo: " + (gs() != null));
				shot("8_tempo");
			}
			if (frame == 765) {
				tap(worldW() - 24 - 40, 36 + 56); // pausa
				float panelH = 900, panelY = (worldH() - panelH) / 2f;
				tap(worldW() / 2f, panelY + panelH - 210 - 4 * (110 + 22) - 55); // menu principal
				log("menu de novo: " + (getScreen() instanceof MenuScreen));
			}
			if (frame == 770) {
				// Como jogar
				tap(worldW() / 2f, worldH() * 0.56f - 350 + 58);
			}
			if (frame == 790) {
				shot("9_como_jogar");
				finish();
			}
		}

		void finish() {
			Gdx.files.absolute(outDir + "/log.txt").writeString(log.toString(), false);
			Gdx.app.exit();
		}
	}
}
