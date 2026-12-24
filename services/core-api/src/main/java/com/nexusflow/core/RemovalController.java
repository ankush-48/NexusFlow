package com.nexusflow.core;

import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.*;
import static com.nexusflow.core.AuthController.status;

@RestController
@RequestMapping("/api/orgs/{org}")
class RemovalController {
    private final JdbcTemplate db;
    private final Tenants tenants;
    private final Events events;
    private final ObjectStorage objects;

    RemovalController(JdbcTemplate db,Tenants tenants,Events events,ObjectStorage objects) {
        this.db=db;this.tenants=tenants;this.events=events;this.objects=objects;
    }

    @DeleteMapping("/projects/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void project(@PathVariable UUID org,@PathVariable UUID id,@AuthenticationPrincipal Sessions.User user) {
        tenants.require(org,user,Tenants.MANAGE);
        String title=db.query("SELECT title FROM projects WHERE org_id=? AND id=? FOR UPDATE",(row,i)->row.getString(1),org,id)
            .stream().findFirst().orElseThrow(()->status(HttpStatus.NOT_FOUND,"Project could not be found."));
        // Locking the tasks first stops an upload from slipping in after the file list is read.
        db.queryForList("SELECT id FROM tasks WHERE org_id=? AND project_id=? ORDER BY id FOR UPDATE",org,id);
        var files=db.query("""
            SELECT a.task_id,a.id FROM attachments a JOIN tasks t ON t.org_id=a.org_id AND t.id=a.task_id
            WHERE t.org_id=? AND t.project_id=?
            """,(row,i)->AttachmentController.key(org,row.getObject(1,UUID.class),row.getObject(2,UUID.class)),org,id);
        db.update("DELETE FROM projects WHERE org_id=? AND id=?",org,id);
        tenants.audit(org,user.id(),"project.deleted",title);
        events.add(org,"project.deleted",Map.of("actorId",user.id(),"projectId",id,"title",title));
        removeAfterCommit(files);
    }

    @DeleteMapping("/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void task(@PathVariable UUID org,@PathVariable UUID id,@AuthenticationPrincipal Sessions.User user) {
        tenants.require(org,user,Tenants.MANAGE);
        String title=db.query("SELECT title FROM tasks WHERE org_id=? AND id=? FOR UPDATE",(row,i)->row.getString(1),org,id)
            .stream().findFirst().orElseThrow(()->status(HttpStatus.NOT_FOUND,"Task could not be found."));
        var files=db.query("SELECT id FROM attachments WHERE org_id=? AND task_id=?",
            (row,i)->AttachmentController.key(org,id,row.getObject(1,UUID.class)),org,id);
        db.update("DELETE FROM tasks WHERE org_id=? AND id=?",org,id);
        tenants.audit(org,user.id(),"task.deleted",title);
        events.add(org,"task.deleted",Map.of("actorId",user.id(),"taskId",id,"title",title));
        removeAfterCommit(files);
    }

    @DeleteMapping("/tasks/{task}/comments/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void comment(@PathVariable UUID org,@PathVariable UUID task,@PathVariable UUID id,@AuthenticationPrincipal Sessions.User user) {
        tenants.require(org,user,Tenants.CONTRIBUTE);
        UUID author=db.query("SELECT author_id FROM comments WHERE org_id=? AND task_id=? AND id=? FOR UPDATE",
            (row,i)->row.getObject(1,UUID.class),org,task,id)
            .stream().findFirst().orElseThrow(()->status(HttpStatus.NOT_FOUND,"Comment could not be found."));
        if (!author.equals(user.id())) tenants.require(org,user,Tenants.MANAGE);
        db.update("DELETE FROM comments WHERE org_id=? AND id=?",org,id);
        tenants.audit(org,user.id(),"comment.deleted",id.toString());
    }

    @DeleteMapping("/rules/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Transactional
    void rule(@PathVariable UUID org,@PathVariable UUID id,@AuthenticationPrincipal Sessions.User user) {
        tenants.require(org,user,Tenants.MANAGE);
        String title=db.query("SELECT title FROM workflow_rules WHERE org_id=? AND id=? FOR UPDATE",(row,i)->row.getString(1),org,id)
            .stream().findFirst().orElseThrow(()->status(HttpStatus.NOT_FOUND,"Workflow could not be found."));
        db.update("DELETE FROM workflow_executions WHERE org_id=? AND rule_id=?",org,id);
        db.update("DELETE FROM workflow_rules WHERE org_id=? AND id=?",org,id);
        tenants.audit(org,user.id(),"workflow.deleted",title);
    }

    private void removeAfterCommit(List<String> keys) {
        if (keys.isEmpty()) return;
        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
            @Override public void afterCommit() {keys.forEach(objects::discard);}
        });
    }
}
