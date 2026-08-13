package com.yuntu.expense.controller;

import com.yuntu.common.result.PageResult;
import com.yuntu.common.result.Result;
import com.yuntu.common.utils.LoginUserContext;
import com.yuntu.expense.dto.TravelApplyDTO;
import com.yuntu.expense.entity.TravelApply;
import com.yuntu.expense.service.TravelApplyService;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.yuntu.common.security.RoleGuard;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.web.bind.annotation.*;

@Slf4j
@RestController
@RequestMapping("/travel")
@RequiredArgsConstructor
public class TravelApplyController {

    private final TravelApplyService travelApplyService;

    @GetMapping("/list")
    public PageResult<TravelApply> getTravelList(
            @RequestParam(required = false) Long tenantId,
            @RequestParam(required = false) Integer status,
            @RequestParam(defaultValue = "1") Integer page,
            @RequestParam(defaultValue = "10") Integer size) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("查询出差申请列表: contextTenantId={}, contextEmpId={}, status={}",
                LoginUserContext.getTenantId(), LoginUserContext.getEmpId(), status);
        Page<TravelApply> pageResult = travelApplyService.getTravelPage(tenantId, status, page, size);
        log.info("查询结果: total={}, records={}", pageResult.getTotal(), pageResult.getRecords().size());
        return PageResult.ok(pageResult.getRecords(), pageResult.getTotal(), pageResult.getCurrent(), pageResult.getSize());
    }

    @GetMapping("/{id}")
    public Result<TravelApplyDTO> getTravelById(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("查询出差申请详情: id={}", id);
        return Result.ok(travelApplyService.getTravelById(id));
    }

    @PostMapping
    public Result<Long> addTravel(@RequestBody TravelApplyDTO dto) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("新增出差申请: {}", dto);
        Long id = travelApplyService.addTravel(dto);
        return Result.ok(id);
    }

    @PutMapping
    public Result<Void> updateTravel(@RequestBody TravelApplyDTO dto) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("修改出差申请: {}", dto);
        travelApplyService.updateTravel(dto);
        return Result.ok();
    }

    @DeleteMapping("/{id}")
    public Result<Void> deleteTravel(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("删除出差申请: id={}", id);
        travelApplyService.deleteTravel(id);
        return Result.ok();
    }

    @PutMapping("/{id}/withdraw")
    public Result<Void> withdrawTravel(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("撤回出差申请: id={}", id);
        travelApplyService.withdrawTravel(id);
        return Result.ok();
    }

    @PutMapping("/{id}/submit")
    public Result<Void> submitTravel(@PathVariable Long id) {
        RoleGuard.requireBusinessOrAdmin();
        log.info("提交出差申请: id={}", id);
        travelApplyService.submitTravel(id);
        return Result.ok();
    }
}
