package com.douglasrac.gemas;

import com.badlogic.gdx.math.Rectangle;
import com.badlogic.gdx.scenes.scene2d.utils.ScissorStack;

/** Recorta o desenho a uma area do mundo. */
public class ScissorHelper {
	private static final Rectangle area = new Rectangle();
	private static final Rectangle scissor = new Rectangle();

	public static boolean push(GemasGame game, float x, float y, float w, float h) {
		area.set(x, y, w, h);
		ScissorStack.calculateScissors(game.viewport.getCamera(),
				game.viewport.getScreenX(), game.viewport.getScreenY(),
				game.viewport.getScreenWidth(), game.viewport.getScreenHeight(),
				game.batch.getTransformMatrix(), area, scissor);
		return ScissorStack.pushScissors(scissor);
	}

	public static void pop() {
		ScissorStack.popScissors();
	}
}
