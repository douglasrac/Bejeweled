package com.douglasrac.gemas;

import com.badlogic.gdx.graphics.Color;
import com.badlogic.gdx.graphics.GL20;
import com.badlogic.gdx.graphics.Texture;
import com.badlogic.gdx.graphics.g2d.SpriteBatch;
import com.badlogic.gdx.math.Interpolation;
import com.badlogic.gdx.math.MathUtils;
import com.badlogic.gdx.utils.Array;

/** Tabuleiro 8x8: regras de combinacao, gemas especiais e animacoes. */
public class Board {
	public static final int N = 8;
	public static final int COLORS = 7;

	public static final int NORMAL = 0, FLAME = 1, HYPER = 2;

	public enum Phase { IDLE, SWAP, SWAP_BACK, CLEAR, FALL }

	static class Gem {
		int color;
		int type = NORMAL;
		float x, y;        // posicao visual em celulas
		float fromX, fromY;
		float vy;
		float scale = 1f;
		boolean dying;
		float born;        // animacao ao virar especial / aparecer
	}

	static class Particle {
		float x, y, vx, vy, life, maxLife, size, rot, vrot;
		final Color color = new Color();
		boolean big;
	}

	static class Popup {
		String text;
		float x, y, life;
		final Color color = new Color();
	}

	public interface Listener {
		void onScore(int points);
		void onBoardSettled();
		void onMove();
	}

	private final GemasGame game;
	private final Listener listener;
	final Gem[][] grid = new Gem[N][N]; // [coluna][linha], linha 0 embaixo

	Phase phase = Phase.IDLE;
	private float t;
	private int ax, ay, bx, by;          // gemas da troca
	private int cascade;
	private boolean landedSound;

	// Dica
	int hintX1 = -1, hintY1, hintX2, hintY2;
	float hintTime;

	// Layout em coordenadas do mundo
	float originX, originY, cell;

	float shake;
	float time;

	final Array<Particle> particles = new Array<Particle>();
	final Array<Popup> popups = new Array<Popup>();

	private final Color tmp = new Color();

	public Board(GemasGame game, Listener listener) {
		this.game = game;
		this.listener = listener;
	}

	public void setLayout(float x, float y, float cellSize) {
		originX = x;
		originY = y;
		cell = cellSize;
	}

	// ----------------------------------------------------------------- montagem

	public void newBoard() {
		do {
			for (int c = 0; c < N; c++) {
				for (int r = 0; r < N; r++) {
					Gem g = new Gem();
					g.x = c;
					g.y = r;
					grid[c][r] = g;
					do {
						g.color = MathUtils.random(COLORS - 1);
					} while (makesRunAtFill(c, r));
				}
			}
		} while (!findMove());
		for (int c = 0; c < N; c++) {
			for (int r = 0; r < N; r++) {
				Gem g = grid[c][r];
				g.y = r + N + 1 + c * 0.35f;
				g.vy = 0;
			}
		}
		particles.clear();
		popups.clear();
		cascade = 0;
		hintX1 = -1;
		landedSound = false;
		phase = Phase.FALL;
	}

	private boolean makesRunAtFill(int c, int r) {
		int k = grid[c][r].color;
		if (c >= 2 && colorAt(c - 1, r) == k && colorAt(c - 2, r) == k) return true;
		if (r >= 2 && colorAt(c, r - 1) == k && colorAt(c, r - 2) == k) return true;
		return false;
	}

	/** Embaralha as cores das gemas normais (quando nao ha jogadas). */
	public void shuffle() {
		int tries = 0;
		do {
			for (int c = 0; c < N; c++) {
				for (int r = 0; r < N; r++) {
					Gem g = grid[c][r];
					if (g.type == NORMAL) {
						do {
							g.color = MathUtils.random(COLORS - 1);
						} while (makesRunAtFill(c, r) && tries < 500);
					}
					g.born = 0.45f;
				}
			}
			tries++;
		} while ((!findMove() || !findRuns().isEmpty()) && tries < 1000);
		addPopup("Embaralhado!", originX + cell * N / 2f, originY + cell * N / 2f, Color.WHITE);
	}

	private int colorAt(int c, int r) {
		if (c < 0 || r < 0 || c >= N || r >= N) return -1;
		Gem g = grid[c][r];
		if (g == null || g.type == HYPER) return -1;
		return g.color;
	}

	// ----------------------------------------------------------------- jogadas

	public boolean isIdle() {
		return phase == Phase.IDLE;
	}

	public boolean inside(int c, int r) {
		return c >= 0 && r >= 0 && c < N && r < N;
	}

	public void trySwap(int x1, int y1, int x2, int y2) {
		if (phase != Phase.IDLE) return;
		if (!inside(x1, y1) || !inside(x2, y2)) return;
		if (Math.abs(x1 - x2) + Math.abs(y1 - y2) != 1) return;
		ax = x1; ay = y1; bx = x2; by = y2;
		swapGrid();
		startMove();
		phase = Phase.SWAP;
		hintX1 = -1;
		listener.onMove();
	}

	private void swapGrid() {
		Gem a = grid[ax][ay];
		grid[ax][ay] = grid[bx][by];
		grid[bx][by] = a;
	}

	private void startMove() {
		t = 0;
		for (int i = 0; i < 2; i++) {
			int c = i == 0 ? ax : bx, r = i == 0 ? ay : by;
			Gem g = grid[c][r];
			g.fromX = g.x;
			g.fromY = g.y;
		}
	}

	private void afterSwap() {
		Gem a = grid[bx][by]; // gema que foi arrastada (agora em b)
		Gem b = grid[ax][ay];
		cascade = 0;

		if (a.type == HYPER || b.type == HYPER) {
			boolean[][] clear = new boolean[N][N];
			if (a.type == HYPER && b.type == HYPER) {
				for (int c = 0; c < N; c++)
					for (int r = 0; r < N; r++)
						clear[c][r] = true;
			} else {
				int target = a.type == HYPER ? b.color : a.color;
				clear[ax][ay] = true;
				clear[bx][by] = true;
				for (int c = 0; c < N; c++)
					for (int r = 0; r < N; r++)
						if (grid[c][r] != null && grid[c][r].type != HYPER && grid[c][r].color == target)
							clear[c][r] = true;
			}
			// o hipercubo usado nao dispara outra limpeza aleatoria
			if (a.type == HYPER) a.type = NORMAL;
			if (b.type == HYPER) b.type = NORMAL;
			int count = startClear(clear, new Array<int[]>(), 0);
			int points = count * 30;
			listener.onScore(points);
			addPopup("+" + points, originX + (bx + 0.5f) * cell, originY + (by + 0.5f) * cell, Color.WHITE);
			shake = 0.35f;
			return;
		}

		Array<Run> runs = findRuns();
		if (runs.isEmpty()) {
			// troca invalida: volta
			swapGrid();
			startMove();
			phase = Phase.SWAP_BACK;
			return;
		}
		resolveRuns(runs, bx, by, ax, ay);
	}

	// ----------------------------------------------------------------- combinacoes

	static class Run {
		int color, length;
		boolean horizontal;
		int c0, r0; // primeira celula
		boolean contains(int c, int r) {
			if (horizontal) return r == r0 && c >= c0 && c < c0 + length;
			return c == c0 && r >= r0 && r < r0 + length;
		}
		int cellC(int i) { return horizontal ? c0 + i : c0; }
		int cellR(int i) { return horizontal ? r0 : r0 + i; }
	}

	Array<Run> findRuns() {
		Array<Run> runs = new Array<Run>();
		for (int r = 0; r < N; r++) {
			int c = 0;
			while (c < N) {
				int k = colorAt(c, r);
				int len = 1;
				while (k >= 0 && c + len < N && colorAt(c + len, r) == k) len++;
				if (k >= 0 && len >= 3) {
					Run run = new Run();
					run.color = k; run.length = len; run.horizontal = true; run.c0 = c; run.r0 = r;
					runs.add(run);
				}
				c += len;
			}
		}
		for (int c = 0; c < N; c++) {
			int r = 0;
			while (r < N) {
				int k = colorAt(c, r);
				int len = 1;
				while (k >= 0 && r + len < N && colorAt(c, r + len) == k) len++;
				if (k >= 0 && len >= 3) {
					Run run = new Run();
					run.color = k; run.length = len; run.horizontal = false; run.c0 = c; run.r0 = r;
					runs.add(run);
				}
				r += len;
			}
		}
		return runs;
	}

	/** Marca as combinacoes para sumir e cria as gemas especiais. */
	private void resolveRuns(Array<Run> runs, int p1c, int p1r, int p2c, int p2r) {
		boolean[][] clear = new boolean[N][N];
		boolean[][] used = new boolean[N][N]; // celula ja reservada para uma especial
		Array<int[]> creations = new Array<int[]>();
		int points = 0;
		float cx = 0, cy = 0;
		int cells = 0;

		for (Run run : runs) {
			for (int i = 0; i < run.length; i++) {
				clear[run.cellC(i)][run.cellR(i)] = true;
				cx += run.cellC(i);
				cy += run.cellR(i);
				cells++;
			}
			points += 50 + (run.length - 3) * 50;
		}

		// Gemas especiais: 5+ em linha vira hipercubo; 4 em linha ou L/T vira gema de fogo
		for (Run run : runs) {
			if (run.length >= 4) {
				int[] pivot = pivot(run, p1c, p1r, p2c, p2r, used);
				if (pivot != null) {
					used[pivot[0]][pivot[1]] = true;
					creations.add(new int[] { pivot[0], pivot[1], run.length >= 5 ? HYPER : FLAME, run.color });
				}
			}
		}
		for (int i = 0; i < runs.size; i++) {
			Run a = runs.get(i);
			if (!a.horizontal) continue;
			for (int j = 0; j < runs.size; j++) {
				Run b = runs.get(j);
				if (b.horizontal || b.color != a.color) continue;
				if (a.contains(b.c0, a.r0) && b.contains(b.c0, a.r0)) {
					int c = b.c0, r = a.r0;
					if (!used[c][r] && a.length < 5 && b.length < 5) {
						used[c][r] = true;
						creations.add(new int[] { c, r, FLAME, a.color });
						points += 100;
					}
				}
			}
		}

		int count = startClear(clear, creations, cells);
		points += Math.max(0, count - cells) * 20;
		points *= (cascade + 1);
		listener.onScore(points);

		if (cells > 0) {
			cx = originX + (cx / cells + 0.5f) * cell;
			cy = originY + (cy / cells + 0.5f) * cell;
			String txt = "+" + points;
			Color col = cascade >= 2 ? Color.GOLD : (cascade == 1 ? Color.CYAN : Color.WHITE);
			addPopup(txt, cx, cy, col);
			if (cascade >= 1) {
				addPopup("Cascata x" + (cascade + 1), cx, cy - cell * 0.7f, Color.ORANGE);
			}
		}
	}

	private int[] pivot(Run run, int p1c, int p1r, int p2c, int p2r, boolean[][] used) {
		if (p1c >= 0 && run.contains(p1c, p1r) && !used[p1c][p1r]) return new int[] { p1c, p1r };
		if (p2c >= 0 && run.contains(p2c, p2r) && !used[p2c][p2r]) return new int[] { p2c, p2r };
		int mid = run.length / 2;
		for (int d = 0; d < run.length; d++) {
			int i = (mid + d) % run.length;
			int c = run.cellC(i), r = run.cellR(i);
			if (!used[c][r]) return new int[] { c, r };
		}
		return null;
	}

	/**
	 * Expande o que sera limpo (explosoes de gemas especiais), cria as novas
	 * especiais e inicia a animacao. Retorna quantas gemas somem.
	 */
	private int startClear(boolean[][] clear, Array<int[]> creations, int baseCells) {
		boolean[][] triggered = new boolean[N][N];
		boolean changed = true;
		while (changed) {
			changed = false;
			for (int c = 0; c < N; c++) {
				for (int r = 0; r < N; r++) {
					Gem g = grid[c][r];
					if (!clear[c][r] || triggered[c][r] || g == null || g.type == NORMAL) continue;
					triggered[c][r] = true;
					changed = true;
					if (g.type == FLAME) {
						for (int dc = -1; dc <= 1; dc++)
							for (int dr = -1; dr <= 1; dr++)
								if (inside(c + dc, r + dr)) clear[c + dc][r + dr] = true;
						explosion(c, r);
					} else if (g.type == HYPER) {
						int target = randomPresentColor();
						for (int cc = 0; cc < N; cc++)
							for (int rr = 0; rr < N; rr++)
								if (grid[cc][rr] != null && grid[cc][rr].type != HYPER && grid[cc][rr].color == target)
									clear[cc][rr] = true;
					}
				}
			}
		}

		for (int[] cr : creations) {
			clear[cr[0]][cr[1]] = false;
			Gem g = grid[cr[0]][cr[1]];
			if (g != null) {
				g.type = cr[2];
				g.color = cr[3];
				g.born = 0.5f;
			}
		}

		int count = 0;
		for (int c = 0; c < N; c++) {
			for (int r = 0; r < N; r++) {
				if (clear[c][r] && grid[c][r] != null) {
					grid[c][r].dying = true;
					count++;
					burst(c, r, grid[c][r].type == HYPER ? Color.WHITE : gemColor(grid[c][r].color), 5);
				}
			}
		}

		if (cascade == 0) game.assets.play(game.assets.match1);
		else if (cascade == 1) game.assets.play(game.assets.match2);
		else game.assets.play(game.assets.match3);

		t = 0;
		phase = Phase.CLEAR;
		return count;
	}

	private int randomPresentColor() {
		Array<Integer> present = new Array<Integer>();
		for (int c = 0; c < N; c++)
			for (int r = 0; r < N; r++)
				if (grid[c][r] != null && grid[c][r].type != HYPER && !grid[c][r].dying && !present.contains(grid[c][r].color, false))
					present.add(grid[c][r].color);
		return present.isEmpty() ? 0 : present.random();
	}

	private void applyGravity() {
		for (int c = 0; c < N; c++) {
			int w = 0;
			for (int r = 0; r < N; r++) {
				Gem g = grid[c][r];
				if (g != null && !g.dying) {
					grid[c][w] = g;
					if (w != r) grid[c][r] = null;
					w++;
				} else {
					grid[c][r] = null;
				}
			}
			int missing = N - w;
			for (int i = 0; i < missing; i++) {
				Gem g = new Gem();
				g.color = MathUtils.random(COLORS - 1);
				g.x = c;
				g.y = N + 0.3f + i * 1.05f;
				grid[c][w + i] = g;
			}
		}
		landedSound = false;
		phase = Phase.FALL;
	}

	/** Procura uma jogada valida; guarda nos campos da dica. */
	public boolean findMove() {
		for (int c = 0; c < N; c++) {
			for (int r = 0; r < N; r++) {
				for (int d = 0; d < 2; d++) {
					int c2 = d == 0 ? c + 1 : c, r2 = d == 0 ? r : r + 1;
					if (!inside(c2, r2)) continue;
					Gem g1 = grid[c][r], g2 = grid[c2][r2];
					if (g1 == null || g2 == null) continue;
					boolean ok;
					if (g1.type == HYPER || g2.type == HYPER) {
						ok = true;
					} else {
						grid[c][r] = g2;
						grid[c2][r2] = g1;
						ok = runAt(c, r) || runAt(c2, r2);
						grid[c][r] = g1;
						grid[c2][r2] = g2;
					}
					if (ok) {
						hintX1 = c; hintY1 = r; hintX2 = c2; hintY2 = r2;
						return true;
					}
				}
			}
		}
		hintX1 = -1;
		return false;
	}

	private boolean runAt(int c, int r) {
		int k = colorAt(c, r);
		if (k < 0) return false;
		int h = 1, v = 1;
		for (int i = c - 1; colorAt(i, r) == k; i--) h++;
		for (int i = c + 1; colorAt(i, r) == k; i++) h++;
		for (int i = r - 1; colorAt(c, i) == k; i--) v++;
		for (int i = r + 1; colorAt(c, i) == k; i++) v++;
		return h >= 3 || v >= 3;
	}

	public void showHint() {
		if (phase == Phase.IDLE && findMove()) {
			hintTime = 3f;
		}
	}

	// ----------------------------------------------------------------- atualizacao

	public void update(float dt) {
		time += dt;
		if (shake > 0) shake = Math.max(0, shake - dt);
		if (hintTime > 0) hintTime -= dt;

		for (int c = 0; c < N; c++)
			for (int r = 0; r < N; r++)
				if (grid[c][r] != null && grid[c][r].born > 0)
					grid[c][r].born = Math.max(0, grid[c][r].born - dt);

		switch (phase) {
		case SWAP:
		case SWAP_BACK: {
			t += dt / 0.17f;
			float a = Interpolation.smooth.apply(Math.min(1f, t));
			moveTo(grid[ax][ay], ax, ay, a);
			moveTo(grid[bx][by], bx, by, a);
			if (t >= 1f) {
				if (phase == Phase.SWAP) afterSwap();
				else phase = Phase.IDLE;
			}
			break;
		}
		case CLEAR: {
			t += dt / 0.24f;
			for (int c = 0; c < N; c++)
				for (int r = 0; r < N; r++)
					if (grid[c][r] != null && grid[c][r].dying)
						grid[c][r].scale = Math.max(0f, 1f - t);
			if (t >= 1f) applyGravity();
			break;
		}
		case FALL: {
			boolean moving = false;
			for (int c = 0; c < N; c++) {
				for (int r = 0; r < N; r++) {
					Gem g = grid[c][r];
					if (g == null) continue;
					if (g.y > r) {
						g.vy += 45f * dt;
						g.y -= g.vy * dt;
						if (g.y <= r) {
							g.y = r;
							g.vy = 0;
						} else {
							moving = true;
						}
					}
				}
			}
			if (!moving) {
				if (!landedSound) {
					game.assets.play(game.assets.fall, 0.6f);
					landedSound = true;
				}
				Array<Run> runs = findRuns();
				if (!runs.isEmpty()) {
					cascade++;
					resolveRuns(runs, -1, -1, -1, -1);
				} else {
					cascade = 0;
					phase = Phase.IDLE;
					listener.onBoardSettled();
				}
			}
			break;
		}
		default:
			break;
		}

		for (int i = particles.size - 1; i >= 0; i--) {
			Particle p = particles.get(i);
			p.life -= dt;
			if (p.life <= 0) {
				particles.removeIndex(i);
				continue;
			}
			p.x += p.vx * dt;
			p.y += p.vy * dt;
			p.vy -= 900f * dt * (p.big ? 0f : 1f);
			p.rot += p.vrot * dt;
		}
		for (int i = popups.size - 1; i >= 0; i--) {
			Popup p = popups.get(i);
			p.life -= dt;
			p.y += 70f * dt;
			if (p.life <= 0) popups.removeIndex(i);
		}
	}

	private void moveTo(Gem g, int c, int r, float a) {
		if (g == null) return;
		g.x = g.fromX + (c - g.fromX) * a;
		g.y = g.fromY + (r - g.fromY) * a;
	}

	// ----------------------------------------------------------------- efeitos

	static Color gemColor(int k) {
		switch (k) {
		case 0: return Color.RED;
		case 1: return Color.ORANGE;
		case 2: return Color.YELLOW;
		case 3: return Color.GREEN;
		case 4: return Color.CYAN;
		case 5: return Color.MAGENTA;
		default: return Color.WHITE;
		}
	}

	private void burst(int c, int r, Color color, int n) {
		float px = originX + (c + 0.5f) * cell, py = originY + (r + 0.5f) * cell;
		for (int i = 0; i < n; i++) {
			Particle p = new Particle();
			p.x = px;
			p.y = py;
			float ang = MathUtils.random(MathUtils.PI2);
			float sp = MathUtils.random(150f, 420f);
			p.vx = MathUtils.cos(ang) * sp;
			p.vy = MathUtils.sin(ang) * sp + 200f;
			p.maxLife = p.life = MathUtils.random(0.4f, 0.8f);
			p.size = MathUtils.random(18f, 34f);
			p.vrot = MathUtils.random(-360f, 360f);
			p.color.set(color);
			particles.add(p);
		}
	}

	private void explosion(int c, int r) {
		shake = Math.max(shake, 0.3f);
		Particle p = new Particle();
		p.x = originX + (c + 0.5f) * cell;
		p.y = originY + (r + 0.5f) * cell;
		p.maxLife = p.life = 0.45f;
		p.size = cell * 4f;
		p.big = true;
		p.color.set(1f, 0.6f, 0.15f, 1f);
		particles.add(p);
		burst(c, r, Color.ORANGE, 12);
	}

	void addPopup(String text, float x, float y, Color color) {
		Popup p = new Popup();
		p.text = text;
		p.x = x;
		p.y = y;
		p.life = 1.1f;
		p.color.set(color);
		popups.add(p);
	}

	// ----------------------------------------------------------------- desenho

	public void render(SpriteBatch batch, int selC, int selR) {
		Assets a = game.assets;
		float sx = 0, sy = 0;
		if (shake > 0) {
			sx = MathUtils.random(-1f, 1f) * 14f * shake;
			sy = MathUtils.random(-1f, 1f) * 14f * shake;
		}
		float ox = originX + sx, oy = originY + sy;
		float size = cell * N;

		// moldura e casas
		game.drawPanel(ox - 14, oy - 14, size + 28, size + 28, tmp.set(0.03f, 0.05f, 0.15f, 0.82f));
		for (int c = 0; c < N; c++) {
			for (int r = 0; r < N; r++) {
				float al = ((c + r) % 2 == 0) ? 0.07f : 0.13f;
				batch.setColor(1f, 1f, 1f, al);
				batch.draw(a.white, ox + c * cell, oy + r * cell, cell, cell);
			}
		}

		// dica
		if (hintTime > 0 && hintX1 >= 0) {
			float pulse = 0.5f + 0.5f * MathUtils.sin(time * 10f);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
			batch.setColor(1f, 1f, 0.6f, 0.35f + 0.45f * pulse);
			drawGlow(batch, ox, oy, hintX1, hintY1, 1.5f);
			drawGlow(batch, ox, oy, hintX2, hintY2, 1.5f);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		}

		// selecao
		if (selC >= 0 && inside(selC, selR)) {
			float pulse = 0.5f + 0.5f * MathUtils.sin(time * 8f);
			batch.setColor(1f, 1f, 1f, 0.18f + 0.12f * pulse);
			batch.draw(a.white, ox + selC * cell, oy + selR * cell, cell, cell);
			batch.setColor(1f, 1f, 1f, 1f);
			batch.draw(a.selector, ox + selC * cell, oy + selR * cell, cell, cell);
		}

		// gemas (recortadas na area do tabuleiro)
		batch.flush();
		boolean clipped = ScissorHelper.push(game, ox, oy, size, size + cell * 0.1f);
		for (int c = 0; c < N; c++) {
			for (int r = 0; r < N; r++) {
				Gem g = grid[c][r];
				if (g != null) drawGem(batch, g, ox, oy);
			}
		}
		batch.flush();
		if (clipped) ScissorHelper.pop();

		// particulas
		batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
		for (Particle p : particles) {
			float lf = p.life / p.maxLife;
			if (p.big) {
				float s = p.size * (1.2f - lf * 0.7f);
				batch.setColor(p.color.r, p.color.g, p.color.b, lf * 0.9f);
				batch.draw(a.glow, p.x - s / 2 + sx, p.y - s / 2 + sy, s, s);
			} else {
				float s = p.size * (0.4f + lf * 0.6f);
				batch.setColor(p.color.r, p.color.g, p.color.b, lf);
				batch.draw(a.sparkle, p.x - s / 2 + sx, p.y - s / 2 + sy, s / 2, s / 2, s, s, 1f, 1f, p.rot,
						0, 0, a.sparkle.getWidth(), a.sparkle.getHeight(), false, false);
			}
		}
		batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		batch.setColor(Color.WHITE);

		// pontos flutuando
		for (Popup p : popups) {
			float alpha = Math.min(1f, p.life * 2.5f);
			tmp.set(p.color.r, p.color.g, p.color.b, alpha);
			game.drawCentered(a.fontMedium, p.text, p.x, p.y, tmp);
		}
	}

	private void drawGlow(SpriteBatch batch, float ox, float oy, float c, float r, float k) {
		float s = cell * k;
		batch.draw(game.assets.glow, ox + (c + 0.5f) * cell - s / 2, oy + (r + 0.5f) * cell - s / 2, s, s);
	}

	private void drawGem(SpriteBatch batch, Gem g, float ox, float oy) {
		Assets a = game.assets;
		float pop = g.born > 0 ? 1f + 0.35f * MathUtils.sin((0.5f - g.born) / 0.5f * MathUtils.PI) : 1f;
		float s = cell * 0.9f * g.scale * pop;
		float cx = ox + (g.x + 0.5f) * cell, cy = oy + (g.y + 0.5f) * cell;

		if (g.type == FLAME) {
			float pulse = 0.5f + 0.5f * MathUtils.sin(time * 9f + g.x);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
			batch.setColor(1f, 0.45f + 0.2f * pulse, 0.1f, 0.75f * g.scale);
			float gs = cell * (1.35f + 0.2f * pulse) * g.scale;
			batch.draw(a.glow, cx - gs / 2, cy - gs / 2, gs, gs);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
		}

		if (g.type == HYPER) {
			tmp.fromHsv((time * 160f) % 360f, 0.55f, 1f);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
			batch.setColor(tmp.r, tmp.g, tmp.b, 0.8f * g.scale);
			float gs = cell * 1.5f * g.scale;
			batch.draw(a.glow, cx - gs / 2, cy - gs / 2, gs, gs);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
			Texture tx = a.gems[6];
			batch.setColor(tmp.r, tmp.g, tmp.b, 1f);
			batch.draw(tx, cx - s / 2, cy - s / 2, s / 2, s / 2, s, s, 1f, 1f, time * 120f,
					0, 0, tx.getWidth(), tx.getHeight(), false, false);
			batch.setColor(1f, 1f, 1f, 0.9f);
			float s2 = s * 0.55f;
			batch.draw(a.sparkle, cx - s2 / 2, cy - s2 / 2, s2 / 2, s2 / 2, s2, s2, 1f, 1f, -time * 200f,
					0, 0, a.sparkle.getWidth(), a.sparkle.getHeight(), false, false);
			batch.setColor(Color.WHITE);
			return;
		}

		batch.setColor(1f, 1f, 1f, 1f);
		Texture tx = a.gems[g.color];
		batch.draw(tx, cx - s / 2, cy - s / 2, s, s);

		if (g.type == FLAME) {
			float pulse = 0.5f + 0.5f * MathUtils.sin(time * 9f + g.x);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE);
			batch.setColor(1f, 0.8f, 0.3f, 0.35f + 0.35f * pulse);
			float s2 = s * 0.7f;
			batch.draw(a.sparkle, cx - s2 / 2, cy - s2 / 2, s2 / 2, s2 / 2, s2, s2, 1f, 1f, time * 90f,
					0, 0, a.sparkle.getWidth(), a.sparkle.getHeight(), false, false);
			batch.setBlendFunction(GL20.GL_SRC_ALPHA, GL20.GL_ONE_MINUS_SRC_ALPHA);
			batch.setColor(Color.WHITE);
		}
	}

	/** Converte posicao do mundo para coluna/linha, ou null se fora. */
	public int cellCol(float wx) {
		return (int) Math.floor((wx - originX) / cell);
	}

	public int cellRow(float wy) {
		return (int) Math.floor((wy - originY) / cell);
	}
}
