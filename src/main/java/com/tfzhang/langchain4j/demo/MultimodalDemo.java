package com.tfzhang.langchain4j.demo;

import dev.langchain4j.data.message.ImageContent;
import dev.langchain4j.data.message.TextContent;
import dev.langchain4j.data.message.UserMessage;
import dev.langchain4j.model.chat.ChatModel;
import dev.langchain4j.model.chat.response.ChatResponse;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Base64;

/**
 * 第（2）课：把文本和本地图片放入同一个 UserMessage。
 */
public final class MultimodalDemo {

    private MultimodalDemo() {
    }

    public static String describeImage(ChatModel visionModel, Path imagePath) throws IOException {
        if (!Files.isRegularFile(imagePath)) {
            throw new IllegalArgumentException("图片文件不存在：" + imagePath);
        }

        String mimeType = Files.probeContentType(imagePath);
        if (mimeType == null || !mimeType.startsWith("image/")) {
            mimeType = "image/png";
        }

        byte[] imageBytes = Files.readAllBytes(imagePath);
        String base64Data = Base64.getEncoder().encodeToString(imageBytes);

        UserMessage userMessage = UserMessage.from(
                TextContent.from("请描述这张图片的内容，并用一句话概括它的用途。"),
                ImageContent.from(base64Data, mimeType)
        );
        ChatResponse response = visionModel.chat(userMessage);
        return response.aiMessage().text();
    }

    /** 第（2）课：图片也可以直接传公网 URL，由模型侧下载后理解。 */
    public static String describeImageUrl(ChatModel visionModel, String imageUrl) {
        if (imageUrl == null || !(imageUrl.startsWith("http://") || imageUrl.startsWith("https://"))) {
            throw new IllegalArgumentException("图片地址必须是 http(s) URL：" + imageUrl);
        }

        UserMessage userMessage = UserMessage.from(
                TextContent.from("请描述这张图片的内容，并用一句话概括它的用途。"),
                ImageContent.from(imageUrl)
        );
        ChatResponse response = visionModel.chat(userMessage);
        return response.aiMessage().text();
    }
}
