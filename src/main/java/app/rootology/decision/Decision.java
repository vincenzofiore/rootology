package app.rootology.decision;

import com.fasterxml.jackson.annotation.JsonCreator;
import com.fasterxml.jackson.annotation.JsonIgnore;

import java.util.List;

/**
 * Output of the decision layer.
 *
 * @param answer the decided values (plant, pest or season names)
 * @param confidence 0.0 to 1.0
 * @param escalate true when a human should look at it (low confidence or out of scope)
 * @param reason short explanation, kept for the experiment record
 * @param called true when a request to Jev was sent for it, even a failed one (#206); for
 * the usage count of this run only, so it is not stored
 */
public record Decision(List<String> answer, double confidence, boolean escalate, String reason,
		@JsonIgnore boolean called) {

	/**
	 * No request was sent. Also how a stored decision, which has no `called`, is read.
	 */
	@JsonCreator
	public Decision(List<String> answer, double confidence, boolean escalate, String reason) {
		this(answer, confidence, escalate, reason, false);
	}

	public static Decision certain(List<String> answer, String reason) {
		return new Decision(answer, 1.0, false, reason);
	}

	public static Decision escalated(String reason) {
		return new Decision(List.of(), 0.0, true, reason);
	}

	/** The same decision, made with a request to Jev. */
	Decision afterCall() {
		return new Decision(answer, confidence, escalate, reason, true);
	}

}
