package com.marvel.resource.infrastructure.mail.core;

import com.marvel.common.core.utils.SpringUtils;
import com.marvel.common.core.utils.StringUtils;
import com.marvel.resource.infrastructure.mail.config.properties.MailProperties;
import jakarta.mail.MessagingException;
import org.apache.commons.io.IOUtils;
import org.springframework.beans.BeanUtils;
import org.springframework.core.io.ByteArrayResource;
import org.springframework.mail.MailPreparationException;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.util.CollectionUtils;

import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.net.URLConnection;
import java.util.*;

/**
 * 邮件发送构建器。
 */
public final class MailBuilder {

    /**
     * 邮件账户配置。
     */
    private MailProperties mailAccount;


    /**
     * 收件人列表。
     */
    private final List<String> tos = new ArrayList<>();

    /**
     * 抄送人列表。
     */
    private final List<String> ccs = new ArrayList<>();

    /**
     * 密送人列表。
     */
    private final List<String> bccs = new ArrayList<>();

    /**
     * 内嵌图片集合。
     */
    private final Map<String, InputStream> images = new LinkedHashMap<>();

    /**
     * 附件文件集合。
     */
    private File[] files = new File[0];

    /**
     * 发件人。
     */
    private String from;

    /**
     * 登录用户。
     */
    private String user;

    /**
     * 登录密码。
     */
    private String pass;

    /**
     * 邮件主题。
     */
    private String subject;

    /**
     * 邮件内容。
     */
    private String content;

    /**
     * 是否 HTML 内容。
     */
    private boolean html;

    /**
     * 私有构造器，统一通过静态工厂创建。
     */
    private MailBuilder() {
    }

    /**
     * 创建邮件构建器，默认使用配置文件中的邮件账户。
     *
     * @return 邮件构建器
     */
    public static MailBuilder of() {
        return new MailBuilder();
    }

    /**
     * 创建邮件构建器，使用指定邮件账户。
     *
     * @param mailAccount 邮件账户
     * @return 邮件构建器
     */
    public static MailBuilder of(MailProperties mailAccount) {
        return new MailBuilder().account(mailAccount);
    }

    /**
     * 设置自定义邮件账户。
     *
     * @param mailAccount 邮件账户
     * @return 当前构建器
     */
    public MailBuilder account(MailProperties mailAccount) {
        this.mailAccount = Objects.requireNonNull(mailAccount, "mailAccount must not be null");
        return this;
    }

    /**
     * 覆盖发件人。
     *
     * @param from 发件人
     * @return 当前构建器
     */
    public MailBuilder from(String from) {
        this.from = from;
        return this;
    }

    /**
     * 覆盖登录用户名。
     *
     * @param user 用户名
     * @return 当前构建器
     */
    public MailBuilder user(String user) {
        this.user = user;
        return this;
    }

    /**
     * 覆盖登录密码或授权码。
     *
     * @param pass 密码或授权码
     * @return 当前构建器
     */
    public MailBuilder pass(String pass) {
        this.pass = pass;
        return this;
    }

    /**
     * 添加收件人，多个邮箱可使用逗号或分号分隔。
     *
     * @param addresses 收件人
     * @return 当前构建器
     */
    public MailBuilder to(String addresses) {
        this.tos.addAll(splitAddress(addresses));
        return this;
    }

    /**
     * 添加收件人。
     *
     * @param addresses 收件人集合
     * @return 当前构建器
     */
    public MailBuilder to(Collection<String> addresses) {
        this.tos.addAll(normalizeAddresses(addresses));
        return this;
    }

    /**
     * 添加抄送人，多个邮箱可使用逗号或分号分隔。
     *
     * @param addresses 抄送人
     * @return 当前构建器
     */
    public MailBuilder cc(String addresses) {
        this.ccs.addAll(splitAddress(addresses));
        return this;
    }

    /**
     * 添加抄送人。
     *
     * @param addresses 抄送人集合
     * @return 当前构建器
     */
    public MailBuilder cc(Collection<String> addresses) {
        this.ccs.addAll(normalizeAddresses(addresses));
        return this;
    }

    /**
     * 添加密送人，多个邮箱可使用逗号或分号分隔。
     *
     * @param addresses 密送人
     * @return 当前构建器
     */
    public MailBuilder bcc(String addresses) {
        this.bccs.addAll(splitAddress(addresses));
        return this;
    }

    /**
     * 添加密送人。
     *
     * @param addresses 密送人集合
     * @return 当前构建器
     */
    public MailBuilder bcc(Collection<String> addresses) {
        this.bccs.addAll(normalizeAddresses(addresses));
        return this;
    }

    /**
     * 设置邮件标题。
     *
     * @param subject 标题
     * @return 当前构建器
     */
    public MailBuilder subject(String subject) {
        this.subject = subject;
        return this;
    }

    /**
     * 设置文本正文。
     *
     * @param content 正文
     * @return 当前构建器
     */
    public MailBuilder text(String content) {
        this.content = content;
        this.html = false;
        return this;
    }

    /**
     * 设置 HTML 正文。
     *
     * @param content 正文
     * @return 当前构建器
     */
    public MailBuilder html(String content) {
        this.content = content;
        this.html = true;
        return this;
    }

    /**
     * 设置正文。
     *
     * @param content 正文
     * @param html    是否 HTML
     * @return 当前构建器
     */
    public MailBuilder content(String content, boolean html) {
        this.content = content;
        this.html = html;
        return this;
    }

    /**
     * 添加内联图片。
     *
     * @param cid         图片 cid
     * @param inputStream 图片输入流
     * @return 当前构建器
     */
    public MailBuilder image(String cid, InputStream inputStream) {
        if (StringUtils.isNotBlank(cid) && inputStream != null) {
            this.images.put(cid, inputStream);
        }
        return this;
    }

    /**
     * 添加内联图片。
     *
     * @param imageMap 图片 cid 与输入流映射
     * @return 当前构建器
     */
    public MailBuilder images(Map<String, InputStream> imageMap) {
        if (!CollectionUtils.isEmpty(imageMap)) {
            imageMap.forEach(this::image);
        }
        return this;
    }

    /**
     * 设置附件。
     *
     * @param files 附件列表
     * @return 当前构建器
     */
    public MailBuilder files(File... files) {
        this.files = files == null ? new File[0] : files;
        return this;
    }

    /**
     * 发送邮件。
     *
     * @return message-id
     */
    public String send() {
        try {
            validate();
            MailProperties account = resolveMailProperties();
            var sender = account.createSender();
            var message = sender.createMimeMessage();
            var helper = new MimeMessageHelper(message, files.length > 0 || !images.isEmpty(), "UTF-8");
            helper.setFrom(account.getFrom());
            helper.setTo(tos.toArray(String[]::new));
            if (!ccs.isEmpty()) helper.setCc(ccs.toArray(String[]::new));
            if (!bccs.isEmpty()) helper.setBcc(bccs.toArray(String[]::new));
            helper.setSubject(subject);
            helper.setText(content, html);
            for (File file : files) helper.addAttachment(file.getName(), file);
            for (var entry : images.entrySet()) {
                byte[] bytes = entry.getValue().readAllBytes();
                String mime = URLConnection.guessContentTypeFromStream(new ByteArrayInputStream(bytes));
                helper.addInline(entry.getKey(), new ByteArrayResource(bytes), mime == null ? "image/png" : mime);
            }
            sender.send(message);
            return message.getMessageID();
        } catch (MessagingException | IOException e) {
            throw new MailPreparationException("邮件构建失败", e);
        } finally {
            images.values().forEach(IOUtils::closeQuietly);
        }
    }

    /**
     * 校验邮件发送必填项。
     */
    private void validate() {
        if (CollectionUtils.isEmpty(tos)) {
            throw new IllegalArgumentException("邮件收件人不能为空");
        }
        if (StringUtils.isBlank(subject)) {
            throw new IllegalArgumentException("邮件标题不能为空");
        }
        if (content == null) {
            throw new IllegalArgumentException("邮件正文不能为空");
        }
    }

    /**
     * 解析实际使用的邮件账户。
     *
     * @return 邮件账户
     */
    private MailProperties resolveMailProperties() {
        MailProperties account = mailAccount;
        if (account == null) {
            account = SpringUtils.getBean(MailProperties.class);
            if (!Boolean.TRUE.equals(account.getEnabled())) throw new IllegalStateException("邮件服务未启用");
        }
        if (StringUtils.isAllBlank(from, user, pass)) {
            return account;
        }
        MailProperties copy = new MailProperties();
        BeanUtils.copyProperties(account, copy);
        copy.setFrom(StringUtils.blankToDefault(from, copy.getFrom()));
        copy.setUser(StringUtils.blankToDefault(user, copy.getUser()));
        copy.setPass(StringUtils.blankToDefault(pass, copy.getPass()));
        return copy;
    }

    /**
     * 拆分逗号或分号分隔的邮箱地址。
     *
     * @param addresses 邮箱地址字符串
     * @return 邮箱地址列表
     */
    private List<String> splitAddress(String addresses) {
        if (StringUtils.isBlank(addresses)) {
            return Collections.emptyList();
        }
        return normalizeAddresses(StringUtils.str2List(addresses.replace(';', ','), ",", true, true));
    }

    /**
     * 过滤并标准化邮箱地址集合。
     *
     * @param addresses 邮箱地址集合
     * @return 标准化后的邮箱地址列表
     */
    private List<String> normalizeAddresses(Collection<String> addresses) {
        if (CollectionUtils.isEmpty(addresses)) {
            return Collections.emptyList();
        }
        List<String> result = new ArrayList<>(addresses.size());
        for (String address : addresses) {
            if (StringUtils.isNotBlank(address)) {
                result.add(address.trim());
            }
        }
        return result;
    }

}
