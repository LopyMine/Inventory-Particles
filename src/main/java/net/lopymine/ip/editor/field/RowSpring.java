package net.lopymine.ip.editor.field;

public class RowSpring {

	private double position;
	private double velocity;
	private double target;

	public void setTarget(double target) {
		this.target = target;
	}

	public void snap(double position) {
		this.position = position;
		this.target = position;
		this.velocity = 0.0D;
	}

	public void jump(double position) {
		this.position = position;
		this.velocity = 0.0D;
	}

	public void tick(double seconds) {
		double stiffness = 420.0D;
		double damping = 2.0D * Math.sqrt(stiffness);
		double maxStep = 1.0D / 120.0D;
		double remaining = Math.min(seconds, 0.1D);
		while (remaining > 0.0D) {
			double step = Math.min(maxStep, remaining);
			double acceleration = -stiffness * (this.position - this.target) - damping * this.velocity;
			this.velocity += acceleration * step;
			this.position += this.velocity * step;
			remaining -= step;
		}
		double restThreshold = 0.05D;
		if (Math.abs(this.position - this.target) < restThreshold && Math.abs(this.velocity) < restThreshold) {
			this.position = this.target;
			this.velocity = 0.0D;
		}
	}

	public boolean isResting() {
		return this.position == this.target && this.velocity == 0.0D;
	}

	public int getOffset() {
		return (int) Math.round(this.position);
	}
}
