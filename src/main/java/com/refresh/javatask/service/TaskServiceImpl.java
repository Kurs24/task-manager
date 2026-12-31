package com.refresh.javatask.service;

import com.refresh.javatask.cache.CacheNames;
import com.refresh.javatask.cache.TaskCacheEvictor;
import com.refresh.javatask.entity.Task;
import com.refresh.javatask.exception.BusinessRuleException;
import com.refresh.javatask.exception.ResourceNotFoundException;
import com.refresh.javatask.mapper.TaskMapper;
import com.refresh.javatask.repository.TaskRepository;
import com.refresh.javatask.requestdto.TaskRequest;
import com.refresh.javatask.responsedto.TaskResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class TaskServiceImpl implements TaskService {

    private final TaskRepository taskRepository;
    private final Clock clock;
    private final TaskCacheEvictor cacheEvictor;

    @Override
    @Transactional
    @Caching(
            evict = {
                    @CacheEvict(cacheNames = CacheNames.TASK_BY_STATUS, key = "#task.status.name()"),
                    @CacheEvict(cacheNames = CacheNames.TASK_BY_STATUS, key = "'ALL'")
            }
    )
    public TaskResponse createTask(TaskRequest task) {
        if (task.getDueDate() != null && task.getDueDate().isBefore(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Due date cannot be in the past");
        }
        Task newTask = Task.builder().title(task.getTitle()).status(task.getStatus()).dueDate(task.getDueDate())
                .description(task.getDescription()).build();
        return TaskMapper.toTaskResponse(taskRepository.save(newTask));
    }

    @Override
    @Cacheable(cacheNames = CacheNames.TASK_BY_STATUS,
            key = "#status == null ? 'ALL' : #status.name()")
    public List<TaskResponse> findTasks(Task.Status status) {
        if (status == null) {
            return taskRepository.findAll().stream().map(TaskMapper::toTaskResponse)
                    .collect(Collectors.toCollection(ArrayList::new));
        } else {
            return taskRepository.findByStatus(status).stream().map(TaskMapper::toTaskResponse)
                    .collect(Collectors.toCollection(ArrayList::new));
        }

    }

    @Override
    @Cacheable(cacheNames = CacheNames.TASK_BY_ID, key = "#id")
    public TaskResponse findTaskById(Long id) {
        Task task = taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task", id));
        return TaskMapper.toTaskResponse(task);
    }

    @Override
    @Transactional
    public TaskResponse updateTask(TaskRequest task, Long id) {

        Task existingTask = taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task", id));
        Task.Status oldStatus = existingTask.getStatus();

        if (task.getDueDate() != null && !task.getDueDate().equals(existingTask.getDueDate()) &&
                task.getDueDate().isBefore(LocalDateTime.now(clock))) {
            throw new BusinessRuleException("Due date cannot be in the past");
        }

        existingTask.setTitle(task.getTitle());
        existingTask.setStatus(task.getStatus());
        existingTask.setDueDate(task.getDueDate());
        existingTask.setDescription(task.getDescription());
        Task savedTask = taskRepository.saveAndFlush(existingTask);
        cacheEvictor.evictAfterCommit(id, EnumSet.of(oldStatus, savedTask.getStatus()));

        return TaskMapper.toTaskResponse(savedTask);
    }

    @Override
    @Transactional
    public void deleteTask(Long id) {
        Task task = taskRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Task", id));
        taskRepository.delete(task);

        //caching
        cacheEvictor.evictAfterCommit(id, EnumSet.of(task.getStatus()));
    }
}
