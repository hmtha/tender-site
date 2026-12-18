package com.example.tender.web;

import com.example.tender.domain.Bid;
import com.example.tender.domain.Tender;
import com.example.tender.domain.User;
import com.example.tender.service.BidService;
import com.example.tender.service.BusinessException;
import com.example.tender.service.CurrentUserService;
import com.example.tender.service.FileStorageService;
import com.example.tender.service.TenderService;
import org.springframework.core.io.Resource;
import org.springframework.http.ContentDisposition;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.stereotype.Controller;
import org.springframework.util.StringUtils;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;

import java.nio.charset.StandardCharsets;

/** 招标文件 / 投标文件下载。 */
@Controller
public class FileController {

    private final TenderService tenderService;
    private final BidService bidService;
    private final FileStorageService storageService;
    private final CurrentUserService currentUserService;

    public FileController(TenderService tenderService,
                          BidService bidService,
                          FileStorageService storageService,
                          CurrentUserService currentUserService) {
        this.tenderService = tenderService;
        this.bidService = bidService;
        this.storageService = storageService;
        this.currentUserService = currentUserService;
    }

    /** 招标文件：随公告公开下载。 */
    @GetMapping("/files/tender/{id}")
    public ResponseEntity<Resource> downloadTenderFile(@PathVariable Long id) {
        Tender tender = tenderService.getPublicById(id);
        if (!StringUtils.hasText(tender.getAttachmentPath())) {
            throw new BusinessException("该招标项目未上传招标文件");
        }
        return asAttachment(tender.getAttachmentPath(), tender.getAttachmentName());
    }

    /** 投标文件：仅投标人本人与管理员可下载（防止串标、商业机密泄露）。 */
    @GetMapping("/files/bid/{bidId}")
    public ResponseEntity<Resource> downloadBidFile(@PathVariable Long bidId, Authentication authentication) {
        User user = currentUserService.require(authentication);
        if (!bidService.canAccessBidFile(bidId, user)) {
            throw new BusinessException("无权下载该投标文件");
        }
        Bid bid = bidService.getById(bidId);
        if (!StringUtils.hasText(bid.getAttachmentPath())) {
            throw new BusinessException("该投标未上传投标文件");
        }
        return asAttachment(bid.getAttachmentPath(), bid.getAttachmentName());
    }

    private ResponseEntity<Resource> asAttachment(String relativePath, String originalName) {
        Resource resource = storageService.loadAsResource(relativePath);
        String filename = StringUtils.hasText(originalName) ? originalName : "download";
        ContentDisposition disposition = ContentDisposition.attachment()
                .filename(filename, StandardCharsets.UTF_8)
                .build();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, disposition.toString())
                .contentType(MediaType.APPLICATION_OCTET_STREAM)
                .body(resource);
    }
}
