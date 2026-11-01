import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.LinkedList;
import java.util.List;
import java.util.NoSuchElementException;
import java.util.Queue;

/*
 * Assignment: Binary Trees (ADS101)
 *
 * SOLUTION (for markers only; do not hand out).
 *
 * The provided code is identical to the starter file. The eight methods are
 * written the way the README suggests: a public method that starts at the
 * root, and a private recursive helper that works on one subtree.
 */
public class BinaryTree {

    // =========================================================================
    //  PROVIDED CODE: do not change anything in this section.
    //  The marker builds its test trees from these Node objects, so if you
    //  change the Node class or the root field, your methods cannot be tested.
    // =========================================================================

    /** One node of the tree. */
    private static class Node {
        int value;
        Node left;    // the left child, or null if there is none
        Node right;   // the right child, or null if there is none

        Node(int value) {
            this.value = value;
        }
    }

    /** The root (top node) of the tree, or null if the tree is empty. */
    private Node root;

    /** Creates an empty tree. */
    public BinaryTree() {
        root = null;
    }

    /**
     * Builds a tree from its level-order listing (README.md explains it), e.g.
     *
     *     BinaryTree tree = BinaryTree.fromLevelOrder(8, 3, 10, 1, 6, null, 14);
     *
     * Values are listed level by level, left to right, and null marks a
     * missing child. fromLevelOrder() with no values gives the empty tree.
     */
    public static BinaryTree fromLevelOrder(Integer... values) {
        BinaryTree tree = new BinaryTree();
        if (values.length == 0 || values[0] == null) {
            return tree;
        }
        tree.root = new Node(values[0]);
        Queue<Node> waiting = new ArrayDeque<>();   // nodes whose children come next
        waiting.add(tree.root);
        int i = 1;
        while (i < values.length) {
            if (waiting.isEmpty()) {
                throw new IllegalArgumentException("The value at position " + i
                        + " has no parent node in " + Arrays.toString(values));
            }
            Node parent = waiting.remove();
            if (values[i] != null) {
                parent.left = new Node(values[i]);
                waiting.add(parent.left);
            }
            i++;
            if (i < values.length && values[i] != null) {
                parent.right = new Node(values[i]);
                waiting.add(parent.right);
            }
            i++;
        }
        return tree;
    }

    /**
     * Returns the tree in level-order notation, e.g. "[8, 3, 10, 1, 6, null, 14]".
     * The empty tree is "[]". README.md, Main.java and the marker's report all
     * write trees this way.
     */
    @Override
    public String toString() {
        List<String> items = new ArrayList<>();
        Queue<Node> queue = new LinkedList<>();   // a LinkedList can hold null
        queue.add(root);
        while (!queue.isEmpty()) {
            Node node = queue.remove();
            if (node == null) {
                items.add("null");
            } else {
                items.add(String.valueOf(node.value));
                queue.add(node.left);
                queue.add(node.right);
            }
        }
        while (!items.isEmpty() && items.get(items.size() - 1).equals("null")) {
            items.remove(items.size() - 1);   // nulls at the end add nothing
        }
        return "[" + String.join(", ", items) + "]";
    }

    // =========================================================================
    //  SOLUTION: the eight methods.
    // =========================================================================

    /**
     * Returns the number of nodes in the tree. The empty tree has size 0.
     */
    public int size() {
        return size(root);
    }

    private int size(Node node) {
        if (node == null) {
            return 0;
        }
        return 1 + size(node.left) + size(node.right);
    }

    /**
     * Returns the number of leaves in the tree. A leaf is a node with no
     * children. The empty tree has 0 leaves.
     */
    public int countLeaves() {
        return countLeaves(root);
    }

    private int countLeaves(Node node) {
        if (node == null) {
            return 0;
        }
        if (node.left == null && node.right == null) {
            return 1;
        }
        return countLeaves(node.left) + countLeaves(node.right);
    }

    /**
     * Returns the height of the tree: the number of edges on the longest path
     * from the root down to a leaf. A tree with one node has height 0, and the
     * empty tree has height -1.
     */
    public int height() {
        return height(root);
    }

    private int height(Node node) {
        if (node == null) {
            return -1;   // so that a leaf gets 1 + max(-1, -1) = 0
        }
        return 1 + Math.max(height(node.left), height(node.right));
    }

    /**
     * Returns true if some node in the tree holds target, and false otherwise.
     * The tree is not necessarily a binary search tree.
     */
    public boolean contains(int target) {
        return contains(root, target);
    }

    private boolean contains(Node node, int target) {
        if (node == null) {
            return false;
        }
        return node.value == target || contains(node.left, target) || contains(node.right, target);
    }

    /**
     * Returns the largest value in the tree.
     *
     * @throws NoSuchElementException if the tree is empty
     */
    public int max() {
        if (root == null) {
            throw new NoSuchElementException("max() of an empty tree");
        }
        return max(root);
    }

    /** The largest value in the subtree whose root is node. node is never null. */
    private int max(Node node) {
        int largest = node.value;
        if (node.left != null) {
            largest = Math.max(largest, max(node.left));
        }
        if (node.right != null) {
            largest = Math.max(largest, max(node.right));
        }
        return largest;
    }

    /**
     * Returns a new list of the values in the tree, in in-order: for every
     * node, first the values in its left subtree, then its own value, then the
     * values in its right subtree. The empty tree gives an empty list.
     */
    public List<Integer> inorder() {
        List<Integer> result = new ArrayList<>();
        inorder(root, result);
        return result;
    }

    private void inorder(Node node, List<Integer> result) {
        if (node == null) {
            return;
        }
        inorder(node.left, result);
        result.add(node.value);
        inorder(node.right, result);
    }

    /**
     * Changes the tree into its mirror image, by swapping the left and right
     * children of every node.
     */
    public void mirror() {
        mirror(root);
    }

    private void mirror(Node node) {
        if (node == null) {
            return;
        }
        Node temp = node.left;
        node.left = node.right;
        node.right = temp;
        mirror(node.left);
        mirror(node.right);
    }

    /**
     * Returns true if the tree is a binary search tree: for every node, all
     * values in its left subtree are smaller than its value, and all values in
     * its right subtree are larger. The empty tree is a binary search tree.
     *
     * (Another correct approach: the tree is a BST exactly when inorder() is
     * strictly increasing.)
     */
    public boolean isBST() {
        return isBST(root, null, null);
    }

    /**
     * True if every value in the subtree whose root is node is larger than low
     * and smaller than high, and the subtree is a BST. A null bound means "no
     * limit on this side".
     */
    private boolean isBST(Node node, Integer low, Integer high) {
        if (node == null) {
            return true;
        }
        if ((low != null && node.value <= low) || (high != null && node.value >= high)) {
            return false;
        }
        return isBST(node.left, low, node.value) && isBST(node.right, node.value, high);
    }
}
