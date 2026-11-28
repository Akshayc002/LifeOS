package com.lifeos.knowledge;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.lifeos.AbstractIntegrationTest;
import com.lifeos.audit.domain.AuditEventRepository;
import com.lifeos.capture.domain.EntityTagRepository;
import com.lifeos.capture.domain.InboxItemRepository;
import com.lifeos.capture.domain.TagRepository;
import com.lifeos.files.StorageService;
import com.lifeos.files.domain.StoredFileRepository;
import com.lifeos.identity.domain.UserPreferenceRepository;
import com.lifeos.identity.domain.UserRepository;
import com.lifeos.identity.security.AuthRateLimiter;
import com.lifeos.knowledge.domain.KnowledgeCollectionRepository;
import com.lifeos.knowledge.domain.KnowledgeItemRepository;
import com.lifeos.knowledge.domain.KnowledgeLinkRepository;
import com.lifeos.personal.domain.ReminderRepository;
import com.lifeos.projects.domain.IdeaRepository;
import com.lifeos.projects.domain.MilestoneRepository;
import com.lifeos.projects.domain.ProjectNoteRepository;
import com.lifeos.projects.domain.ProjectRepository;
import com.lifeos.projects.domain.TaskRepository;
import jakarta.servlet.http.Cookie;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.PDPage;
import org.apache.pdfbox.pdmodel.PDPageContentStream;
import org.apache.pdfbox.pdmodel.font.PDType1Font;
import org.apache.pdfbox.pdmodel.font.Standard14Fonts;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

class KnowledgeHubIntegrationTest extends AbstractIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @MockitoBean
    private StorageService storageService;

    @Autowired
    private KnowledgeLinkRepository linkRepository;

    @Autowired
    private KnowledgeItemRepository itemRepository;

    @Autowired
    private KnowledgeCollectionRepository collectionRepository;

    @Autowired
    private StoredFileRepository storedFileRepository;

    @Autowired
    private ReminderRepository reminderRepository;

    @Autowired
    private ProjectNoteRepository noteRepository;

    @Autowired
    private TaskRepository taskRepository;

    @Autowired
    private MilestoneRepository milestoneRepository;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private IdeaRepository ideaRepository;

    @Autowired
    private EntityTagRepository entityTagRepository;

    @Autowired
    private TagRepository tagRepository;

    @Autowired
    private InboxItemRepository inboxItemRepository;

    @Autowired
    private AuditEventRepository auditEventRepository;

    @Autowired
    private UserPreferenceRepository preferenceRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuthRateLimiter rateLimiter;

    private Cookie xsrf;
    private MockHttpSession ownerSession;
    private final Map<String, byte[]> inMemoryObjects = new ConcurrentHashMap<>();

    @BeforeEach
    void setupOwner() throws Exception {
        inMemoryObjects.clear();
        doAnswer(invocation -> {
            String key = invocation.getArgument(0);
            InputStream stream = invocation.getArgument(1);
            inMemoryObjects.put(key, stream.readAllBytes());
            return null;
        }).when(storageService).putObject(anyString(), any(InputStream.class), anyLong(), anyString());

        when(storageService.openObject(anyString())).thenAnswer(invocation -> {
            String key = invocation.getArgument(0);
            return new ByteArrayInputStream(inMemoryObjects.getOrDefault(key, new byte[0]));
        });

        doAnswer(invocation -> {
            inMemoryObjects.remove((String) invocation.getArgument(0));
            return null;
        }).when(storageService).deleteObject(anyString());

        linkRepository.deleteAll();
        itemRepository.deleteAll();
        collectionRepository.deleteAll();
        storedFileRepository.deleteAll();
        reminderRepository.deleteAll();
        noteRepository.deleteAll();
        taskRepository.deleteAll();
        milestoneRepository.deleteAll();
        projectRepository.deleteAll();
        ideaRepository.deleteAll();
        entityTagRepository.deleteAll();
        tagRepository.deleteAll();
        inboxItemRepository.deleteAll();
        auditEventRepository.deleteAll();
        preferenceRepository.deleteAll();
        userRepository.deleteAll();
        rateLimiter.reset("login:127.0.0.1");
        rateLimiter.reset("bootstrap:127.0.0.1");

        MvcResult init = mockMvc.perform(get("/api/v1/auth/status"))
                .andExpect(status().isOk())
                .andReturn();
        xsrf = init.getResponse().getCookie("XSRF-TOKEN");

        MvcResult bootstrap = mockMvc.perform(post("/api/v1/auth/bootstrap")
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "akshay@example.com",
                                  "displayName": "Akshay",
                                  "password": "StrongPassword!123"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        ownerSession = (MockHttpSession) bootstrap.getRequest().getSession(false);
    }

    @Test
    void collectionsDocumentsExtractionLinksAndSearchWorkEndToEnd() throws Exception {
        mockMvc.perform(get("/api/v1/knowledge/items")).andExpect(status().isUnauthorized());

        // 1. Create collection
        MvcResult colRes = mockMvc.perform(post("/api/v1/knowledge/collections")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "name": "Distributed Systems",
                                  "description": "Papers and architecture notes"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("Distributed Systems"))
                .andReturn();
        String collectionId = objectMapper.readTree(colRes.getResponse().getContentAsString()).get("id").asText();

        // 2. Upload PDF document & verify extraction + download + global search on extracted text
        byte[] pdfBytes;
        try (PDDocument doc = new PDDocument();
             ByteArrayOutputStream out = new ByteArrayOutputStream()) {
            PDPage page = new PDPage();
            doc.addPage(page);
            try (PDPageContentStream cs = new PDPageContentStream(doc, page)) {
                cs.beginText();
                cs.setFont(new PDType1Font(Standard14Fonts.FontName.HELVETICA), 12);
                cs.newLineAtOffset(50, 700);
                cs.showText("Raft Consensus Algorithm Quorum Replication");
                cs.endText();
            }
            doc.save(out);
            pdfBytes = out.toByteArray();
        }

        MockMultipartFile pdfFile = new MockMultipartFile(
                "file",
                "raft-paper.pdf",
                "application/pdf",
                pdfBytes
        );

        MvcResult uploadRes = mockMvc.perform(multipart("/api/v1/knowledge/items/upload")
                        .file(pdfFile)
                        .param("collectionId", collectionId)
                        .param("title", "Raft Consensus Paper")
                        .param("tags", "consensus", "systems")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.itemType").value("PDF"))
                .andExpect(jsonPath("$.extractionStatus").value("EXTRACTED"))
                .andExpect(jsonPath("$.pageCount").value(1))
                .andExpect(jsonPath("$.collectionName").value("Distributed Systems"))
                .andReturn();
        String pdfItemId = objectMapper.readTree(uploadRes.getResponse().getContentAsString()).get("id").asText();
        assertThat(inMemoryObjects).hasSize(1);

        // Download preserved original PDF
        MvcResult dlRes = mockMvc.perform(get("/api/v1/knowledge/items/" + pdfItemId + "/file")
                        .session(ownerSession))
                .andExpect(status().isOk())
                .andReturn();
        assertThat(dlRes.getResponse().getContentAsByteArray()).isEqualTo(pdfBytes);

        // Global Search finds PDF by extracted content word ("quorum")
        mockMvc.perform(get("/api/v1/search")
                        .session(ownerSession)
                        .param("q", "quorum")
                        .param("types", "KNOWLEDGE_ITEM"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalCount").value(1))
                .andExpect(jsonPath("$.results[0].title").value("Raft Consensus Paper"));

        // 3. Create bookmark & project, then link PDF -> Bookmark and PDF -> Project
        MvcResult linkItemRes = mockMvc.perform(post("/api/v1/knowledge/items")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "itemType": "LINK",
                                  "title": "Raft Visualization",
                                  "sourceUrl": "https://raft.github.io/"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceDomain").value("raft.github.io"))
                .andReturn();
        String linkItemId = objectMapper.readTree(linkItemRes.getResponse().getContentAsString()).get("id").asText();

        MvcResult projRes = mockMvc.perform(post("/api/v1/projects")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\": \"Build KV Store\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        String projectId = objectMapper.readTree(projRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/knowledge/items/" + pdfItemId + "/links")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetType": "KNOWLEDGE_ITEM",
                                  "targetId": "%s",
                                  "relationLabel": "companion visualization"
                                }
                                """.formatted(linkItemId)))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/v1/knowledge/items/" + pdfItemId + "/links")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "targetType": "PROJECT",
                                  "targetId": "%s",
                                  "relationLabel": "architecture reference"
                                }
                                """.formatted(projectId)))
                .andExpect(status().isCreated());

        // Verify backlinks appear on target knowledge item and project
        mockMvc.perform(get("/api/v1/knowledge/items/" + linkItemId).session(ownerSession))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.backlinks.length()").value(1))
                .andExpect(jsonPath("$.backlinks[0].sourceTitle").value("Raft Consensus Paper"));

        mockMvc.perform(get("/api/v1/knowledge/backlinks")
                        .session(ownerSession)
                        .param("targetType", "PROJECT")
                        .param("targetId", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1));

        // 4. Convert Inbox Item -> Knowledge without losing original inbox record
        MvcResult inboxRes = mockMvc.perform(post("/api/v1/capture/inbox")
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "title": "PostgreSQL GIN Notes",
                                  "rawContent": "GIN indexes accelerate tsvector full-text search"
                                }
                                """))
                .andExpect(status().isCreated())
                .andReturn();
        String inboxId = objectMapper.readTree(inboxRes.getResponse().getContentAsString()).get("id").asText();

        mockMvc.perform(post("/api/v1/knowledge/items/from-inbox/" + inboxId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sourceInboxItemId").value(inboxId));

        // 5. Update and delete PDF item -> removes stored object from storage
        mockMvc.perform(patch("/api/v1/knowledge/items/" + pdfItemId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"description\": \"Updated Raft notes\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.description").value("Updated Raft notes"));

        mockMvc.perform(delete("/api/v1/knowledge/items/" + pdfItemId)
                        .session(ownerSession)
                        .cookie(xsrf)
                        .header("X-XSRF-TOKEN", xsrf.getValue()))
                .andExpect(status().isNoContent());

        assertThat(inMemoryObjects).isEmpty();
    }
}
