package com.user.controller;

import com.baomidou.mybatisplus.extension.service.IService;
import com.baomidou.mybatisplus.extension.service.impl.ServiceImpl;
import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.user.common.Result;
import com.user.entity.SysPost;
import com.user.entity.SysUserPost;
import com.user.mapper.SysPostMapper;
import com.user.mapper.SysUserPostMapper;
import org.springframework.stereotype.Service;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
class SysUserPostService extends ServiceImpl<SysUserPostMapper, SysUserPost> { }
@Service
class SysPostQueryService extends ServiceImpl<SysPostMapper, SysPost> { }

/** 用户-岗位关联：/api/user-post */
@RestController
@RequestMapping("/api/user-post")
public class UserPostController extends BaseRelationController<SysUserPost> {

    private final SysUserPostService service;
    private final SysPostQueryService postService;

    public UserPostController(SysUserPostService service, SysPostQueryService postService) {
        this.service = service;
        this.postService = postService;
    }

    @Override protected IService<SysUserPost> service() { return service; }
    @Override protected List<String> filterKeys() { return List.of("user_id", "post_id"); }

    /** 查询某用户已分配的岗位（含岗位详情） */
    @GetMapping("/posts-of-user")
    public Object postsOfUser(@RequestParam Long userId) {
        List<Long> postIds = service.list(new QueryWrapper<SysUserPost>().eq("user_id", userId))
                .stream().map(SysUserPost::getPostId).collect(Collectors.toList());
        if (postIds.isEmpty()) return Result.ok(List.of());
        return Result.ok(postService.list(new QueryWrapper<SysPost>().in("id", postIds)));
    }

    /** 覆盖式设置用户岗位 */
    @PostMapping("/assign")
    public Object assign(@RequestParam Long userId, @RequestBody List<Long> postIds) {
        service.remove(new QueryWrapper<SysUserPost>().eq("user_id", userId));
        if (postIds != null) {
            for (Long postId : postIds) {
                SysUserPost up = new SysUserPost();
                up.setUserId(userId);
                up.setPostId(postId);
                service.save(up);
            }
        }
        return Result.ok("岗位分配成功", null);
    }
}
