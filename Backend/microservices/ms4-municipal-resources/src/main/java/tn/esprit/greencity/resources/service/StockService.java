package tn.esprit.greencity.resources.service;

import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;
import tn.esprit.greencity.resources.dto.StockItemRequest;
import tn.esprit.greencity.resources.dto.StockItemResponse;
import tn.esprit.greencity.resources.dto.StockMovementRequest;
import tn.esprit.greencity.resources.dto.StockMovementResponse;
import tn.esprit.greencity.resources.entity.MovementType;
import tn.esprit.greencity.resources.entity.StockItem;
import tn.esprit.greencity.resources.entity.StockMovement;
import tn.esprit.greencity.resources.exception.ConflictException;
import tn.esprit.greencity.resources.exception.ForbiddenException;
import tn.esprit.greencity.resources.exception.ResourceNotFoundException;
import tn.esprit.greencity.resources.repository.StockItemRepository;
import tn.esprit.greencity.resources.repository.StockMovementRepository;
import tn.esprit.greencity.resources.security.CurrentUser;
import tn.esprit.greencity.resources.security.CurrentUser.Identity;
import tn.esprit.greencity.resources.security.CurrentUser.Role;

@Service
public class StockService {

    private final StockItemRepository items;
    private final StockMovementRepository movements;
    private final TaskAccess taskAccess;
    private final CurrentUser currentUser;
    private final TransactionTemplate transaction;

    public StockService(
            StockItemRepository items,
            StockMovementRepository movements,
            TaskAccess taskAccess,
            CurrentUser currentUser,
            TransactionTemplate transaction) {
        this.items = items;
        this.movements = movements;
        this.taskAccess = taskAccess;
        this.currentUser = currentUser;
        this.transaction = transaction;
    }

    public List<StockItemResponse> findAll(Long taskId) {
        return items.findByCityIdOrderByName(taskAccess.requireCity(taskId)).stream()
                .map(StockItemResponse::from)
                .toList();
    }

    @Transactional
    public StockItemResponse create(StockItemRequest request) {
        Long cityId = currentUser.requireRole(Role.ADMIN).requireCity();
        String name = request.name().trim();
        if (items.existsByCityIdAndNameIgnoreCase(cityId, name)) {
            throw new ConflictException(name + " is already in the stock");
        }
        StockItem item = items.save(new StockItem(name, request.description(), request.quantityAvailable(),
                request.minimumQuantity(), request.unit().trim(), cityId));
        if (request.quantityAvailable() > 0) {
            movements.save(new StockMovement(item, MovementType.IN, request.quantityAvailable(), null));
        }
        return StockItemResponse.from(item);
    }

    @Transactional(readOnly = true)
    public List<StockMovementResponse> findMovements(Long itemId) {
        currentUser.requireRole(Role.ADMIN);
        StockItem item = items.findById(itemId).orElseThrow(() -> notFound(itemId));
        currentUser.requireAdminOf(item.getCityId());
        return movements.findTop50ByStockItemIdOrderByIdDesc(itemId).stream().map(StockMovementResponse::from).toList();
    }

    /**
     * An administrator manages the stock of the city. An employee only takes material out, for their own task in
     * progress. MS3 is asked before the transaction, so a slow answer keeps no row locked.
     */
    public StockItemResponse move(Long itemId, StockMovementRequest request) {
        Identity user = currentUser.requireRole(Role.ADMIN, Role.EMPLOYEE);
        if (!user.isAdmin() && request.movementType() != MovementType.OUT) {
            throw new ForbiddenException("Access denied: an employee can only take material out of the stock");
        }
        Long cityId = user.isAdmin() && request.taskId() == null
                ? user.requireCity() : taskAccess.requireCityOfRunningTask(request.taskId());
        return transaction.execute(status -> move(itemId, request, cityId));
    }

    private StockItemResponse move(Long itemId, StockMovementRequest request, Long cityId) {
        StockItem item = items.findAndLock(itemId).orElseThrow(() -> notFound(itemId));
        if (!item.getCityId().equals(cityId)) {
            throw new ForbiddenException("Access denied: this belongs to another city");
        }
        boolean out = request.movementType() == MovementType.OUT;
        if (out && request.quantity() > item.getQuantityAvailable()) {
            throw new ConflictException("Only " + item.getQuantityAvailable() + " " + item.getUnit() + " of "
                    + item.getName() + " left");
        }
        item.add(out ? -request.quantity() : request.quantity());
        movements.save(new StockMovement(item, request.movementType(), request.quantity(), request.taskId()));
        return StockItemResponse.from(item);
    }

    private static ResourceNotFoundException notFound(Long id) {
        return new ResourceNotFoundException("Stock item not found with id: " + id);
    }
}
