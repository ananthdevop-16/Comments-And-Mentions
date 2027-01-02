package com.comments.server;

import com.comments.server.dto.response.AuthorResponse;
import com.comments.server.dto.response.CommentResponse;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;

class ServerApplicationIT extends AbstractIntegrationTest {

	@Test
	void contextLoads() {
	}

	@Test
	void serializesAllFiveHundredReplyLevelsInAPage() {
		AuthorResponse author = new AuthorResponse(1L, "Bulk user");
		CommentResponse root = CommentResponse.builder().id(1L).author(author).build();
		CommentResponse parent = root;
		for (long id = 2; id <= 501; id++) {
			CommentResponse reply = CommentResponse.builder()
					.id(id).parentId(parent.getId()).author(author).build();
			parent.getReplies().add(reply);
			parent = reply;
		}

		String json = objectMapper.writeValueAsString(Map.of("content", List.of(root)));
		assertThat(json).contains("\"id\":501").containsOnlyOnce("\"replies\":[]");
	}

}
