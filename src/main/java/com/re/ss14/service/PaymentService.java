package com.re.ss14.service;

import com.re.ss14.entity.Order;
import com.re.ss14.entity.Product;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.Session;
import org.hibernate.SessionFactory;
import org.hibernate.Transaction;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * PHÂN TÍCH LOGIC
 * 1. Vấn đề: Code chạy thiếu Transaction khiến các câu lệnh rời rạc, không thể quay lui dữ liệu.
 * 2. Nguyên nhân lỗi:
 * Nếu bước "Hoàn kho" bị lỗi (ví dụ: productId trả về null), lệnh cập nhật đơn hàng
 * ở Bước 1 đã thực thi thành công và không bị thu hồi
 * 3. Thiệt hại cho kho hàng:
 * Sai lệch tồn kho: Đơn hàng hủy nhưng sản phẩm không được hoàn trả vào kho
 * Thất thoát cơ hội bán hàng và doanh thu do hệ thống ghi nhận thiếu tồn kho thực tế
 * 4. Giải pháp: Sử dụng chuẩn Transaction trong Hibernate để đảm bảo tính nguyên tử (Atomicity)
 */


@Service
public class PaymentService {

    private final SessionFactory sessionFactory;

    @Autowired
    public PaymentService(EntityManagerFactory entityManagerFactory) {
        this.sessionFactory = entityManagerFactory.unwrap(SessionFactory.class);
    }

    public void cancelOrder(Long orderId) {
        Session session = sessionFactory.openSession();
        Transaction tx = null;

        try {
            tx = session.beginTransaction();

            Order order = session.find(Order.class, orderId);
            if (order == null) {
                throw new Exception("Đơn hàng không tồn tại!");
            }

            // Bước 1: Hủy đơn hàng
            order.setStatus("CANCELLED");
            session.merge(order);

            // Bước 2: Hoàn kho
            Product product = session.find(Product.class, order.getProductId());
            if (product != null) {
                product.setStock(product.getStock() + order.getQuantity());
                session.merge(product);
            }

            tx.commit();
            System.out.println("Hủy đơn và hoàn kho thành công!");

        } catch (Exception e) {
            if (tx != null) tx.rollback();
            System.out.println("Lỗi: " + e.getMessage());
        } finally {
            session.close();
        }
    }
}

