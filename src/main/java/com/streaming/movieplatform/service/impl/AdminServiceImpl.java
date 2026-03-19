package com.streaming.movieplatform.service.impl;

import com.streaming.movieplatform.dto.AdminBannerRequest;
import com.streaming.movieplatform.dto.AdminDashboardStats;
import com.streaming.movieplatform.dto.AdminGenreRequest;
import com.streaming.movieplatform.dto.AdminPlanRequest;
import com.streaming.movieplatform.dto.AdminUserUpdateRequest;
import com.streaming.movieplatform.entity.Banner;
import com.streaming.movieplatform.entity.Genre;
import com.streaming.movieplatform.entity.Movie;
import com.streaming.movieplatform.entity.Role;
import com.streaming.movieplatform.entity.SubscriptionPlan;
import com.streaming.movieplatform.entity.User;
import com.streaming.movieplatform.entity.UserSubscription;
import com.streaming.movieplatform.entity.WalletTransaction;
import com.streaming.movieplatform.enums.RoleName;
import com.streaming.movieplatform.enums.SubscriptionStatus;
import com.streaming.movieplatform.enums.TransactionStatus;
import com.streaming.movieplatform.enums.TransactionType;
import com.streaming.movieplatform.exception.ResourceNotFoundException;
import com.streaming.movieplatform.repository.BannerRepository;
import com.streaming.movieplatform.repository.CommentRepository;
import com.streaming.movieplatform.repository.GenreRepository;
import com.streaming.movieplatform.repository.MovieRepository;
import com.streaming.movieplatform.repository.RoleRepository;
import com.streaming.movieplatform.repository.SubscriptionPlanRepository;
import com.streaming.movieplatform.repository.UserRepository;
import com.streaming.movieplatform.repository.UserSubscriptionRepository;
import com.streaming.movieplatform.repository.WalletTransactionRepository;
import com.streaming.movieplatform.service.AdminService;
import com.streaming.movieplatform.service.StorageService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

@Service
@Transactional
public class AdminServiceImpl implements AdminService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final GenreRepository genreRepository;
    private final BannerRepository bannerRepository;
    private final MovieRepository movieRepository;
    private final SubscriptionPlanRepository subscriptionPlanRepository;
    private final UserSubscriptionRepository userSubscriptionRepository;
    private final WalletTransactionRepository walletTransactionRepository;
    private final CommentRepository commentRepository;
    private final StorageService storageService;

    public AdminServiceImpl(UserRepository userRepository,
                            RoleRepository roleRepository,
                            GenreRepository genreRepository,
                            BannerRepository bannerRepository,
                            MovieRepository movieRepository,
                            SubscriptionPlanRepository subscriptionPlanRepository,
                            UserSubscriptionRepository userSubscriptionRepository,
                            WalletTransactionRepository walletTransactionRepository,
                            CommentRepository commentRepository,
                            StorageService storageService) {
        this.userRepository = userRepository;
        this.roleRepository = roleRepository;
        this.genreRepository = genreRepository;
        this.bannerRepository = bannerRepository;
        this.movieRepository = movieRepository;
        this.subscriptionPlanRepository = subscriptionPlanRepository;
        this.userSubscriptionRepository = userSubscriptionRepository;
        this.walletTransactionRepository = walletTransactionRepository;
        this.commentRepository = commentRepository;
        this.storageService = storageService;
    }

    @Override
    @Transactional(readOnly = true)
    public AdminDashboardStats getDashboardStats() {
        AdminDashboardStats stats = new AdminDashboardStats();
        List<User> users = userRepository.findAll();
        List<Movie> movies = movieRepository.findAll();
        List<WalletTransaction> transactions = walletTransactionRepository.findAll();
        List<UserSubscription> subscriptions = userSubscriptionRepository.findAll();

        stats.setTotalUsers(users.size());
        stats.setTotalMovies(movies.size());
        stats.setTotalComments(commentRepository.count());
        stats.setTotalViewCount(movies.stream().mapToLong(Movie::getViewCount).sum());
        stats.setWalletRevenue(transactions.stream()
                .filter(tx -> tx.getStatus() == TransactionStatus.SUCCESS && tx.getType() == TransactionType.SUBSCRIPTION_PURCHASE)
                .map(WalletTransaction::getAmount)
                .reduce(BigDecimal.ZERO, BigDecimal::add));
        stats.setActiveSubscriptions(subscriptions.stream()
                .filter(sub -> sub.getStatus() == SubscriptionStatus.ACTIVE && !sub.getEndDate().isBefore(LocalDate.now()))
                .count());
        return stats;
    }

    @Override
    @Transactional(readOnly = true)
    public List<User> getAllUsers() {
        return userRepository.findAll();
    }

    @Override
    public User updateUser(AdminUserUpdateRequest request) {
        User user = userRepository.findById(request.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy user"));
        user.setFullName(request.getFullName());
        user.setEmail(request.getEmail());
        user.setPhone(request.getPhone());
        user.setEnabled(request.isEnabled());

        Set<Role> roles = new HashSet<>();
        java.util.List<String> requestedRoles = request.getRoleNames() == null ? java.util.List.of() : request.getRoleNames();
        for (String roleName : requestedRoles) {
            roles.add(roleRepository.findByName(RoleName.valueOf(roleName))
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy role " + roleName)));
        }
        user.setRoles(roles);
        return userRepository.save(user);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Genre> getAllGenres() {
        return genreRepository.findAllByOrderByNameAsc();
    }

    @Override
    public Genre saveGenre(AdminGenreRequest request) {
        Genre genre = request.getId() == null ? new Genre() : genreRepository.findById(request.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy thể loại"));
        genre.setName(request.getName());
        genre.setDescription(request.getDescription());
        return genreRepository.save(genre);
    }

    @Override
    public void deleteGenre(Long genreId) {
        genreRepository.deleteById(genreId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<Banner> getAllBanners() {
        return bannerRepository.findAll();
    }

    @Override
    public Banner saveBanner(AdminBannerRequest request) {
        Banner banner = request.getId() == null ? new Banner() : bannerRepository.findById(request.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy banner"));
        banner.setTitle(request.getTitle());
        banner.setSubtitle(request.getSubtitle());
        banner.setImageUrl(storageService.store(request.getImageFile(), "banners", request.getExistingImageUrl()));
        banner.setCtaText(request.getCtaText());
        banner.setCtaLink(request.getCtaLink());
        banner.setDisplayOrder(request.getDisplayOrder());
        banner.setActive(request.isActive());
        if (request.getMovieId() != null) {
            Movie movie = movieRepository.findById(request.getMovieId())
                    .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy phim liên kết banner"));
            banner.setMovie(movie);
        } else {
            banner.setMovie(null);
        }
        return bannerRepository.save(banner);
    }

    @Override
    public void deleteBanner(Long bannerId) {
        bannerRepository.deleteById(bannerId);
    }

    @Override
    @Transactional(readOnly = true)
    public List<SubscriptionPlan> getAllPlans() {
        return subscriptionPlanRepository.findAll();
    }

    @Override
    public SubscriptionPlan savePlan(AdminPlanRequest request) {
        SubscriptionPlan plan = request.getId() == null ? new SubscriptionPlan() : subscriptionPlanRepository.findById(request.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Không tìm thấy gói thành viên"));
        plan.setName(request.getName());
        plan.setAccessLevel(request.getAccessLevel());
        plan.setPrice(request.getPrice());
        plan.setDurationDays(request.getDurationDays());
        plan.setActive(request.isActive());
        plan.setFeatureDescription(request.getFeatureDescription());
        return subscriptionPlanRepository.save(plan);
    }

    @Override
    public void deletePlan(Long planId) {
        subscriptionPlanRepository.deleteById(planId);
    }
}
